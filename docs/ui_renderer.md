# Renderer

Shows a screen in a skin and reports what a finger did. It is the only part that knows both the [screen description](ui_spec.md) and the [skin contract](ui_skin.md), and one renderer serves every skin (P7.5 of the [principles](principles.md)).

## Purpose

`Renderer` fills the window with a header bar, one scrolling page and a tab bar. The page is the screen's title, then each group's title and elements. If a screen has a screen inside, that one is shown, above the tab bar of the screen around it.

Both bars are always there and reach under the system's bars. An empty one is only as tall as the system's. A group in a bar shows no title.

| Contract line    | The page                                                                                                                     | A list                                                                                                                                                                 |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show a screen in a skin                                                                                                      | Show the elements of a group, however many                                                                                                                             |
| Given            | A `Screen`, a `Skin` and what to call with an `Event`                                                                        | A `Group`                                                                                                                                                              |
| Can be           | Light or dark, as the phone is set                                                                                           | Scrolled to any place                                                                                                                                                  |
| Reports          | The events of its elements                                                                                                   | Nothing                                                                                                                                                                |
| Always true      | Every color, also the answer to a touch, is the skin's for the phone's tone (P1.6). A change of tone keeps the scroll place  | A row is keyed by its id, so it stays in view when rows come above it (P4.1). Elements are asked for only in view and, for their ids, a few hundred places around      |
| Relies on        | Compose: `isSystemInDarkTheme` follows the phone, `safeDrawing` is the space of the system bars, and a list's state is saved | Ids that are used once. Compose: a lazy list keeps its place by key and reads the keys of a few hundred places around it                                               |
| How it is proven | By the types: a skin hands out only a `Shade`                                                                                | [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt), with a list of 50,000 and with rows that come above |
| How it is judged | By eye on a phone: both looks, and the change between them                                                                   | By eye: the scrolling                                                                                                                                                  |

| Contract line    | A toolbar                                                                                            | The tab bar                                                                                                                                                              |
| ---------------- | ---------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Job              | Show buttons, on the page or in the header bar                                                       | Show the tabs and which one is chosen                                                                                                                                    |
| Given            | A `Group` of actions and the surface it lies on                                                      | A `Group` of picks                                                                                                                                                       |
| Can be           | One line or several                                                                                  | Any tab chosen                                                                                                                                                           |
| Reports          | The events of its actions                                                                            | `Tapped` of a pick. The app then describes another screen inside                                                                                                         |
| Always true      | Buttons that do not fit continue on the next line. None is cut off, and none scrolls sideways (P6.6) | Each tab keeps its scroll place while the app runs. There is no swipe between tabs (P6.6). The last row scrolls clear of the bar                                         |
| Relies on        | Compose: `FlowRow` puts what does not fit on the next line                                           | Screens inside with ids of their own. Compose: `SaveableStateProvider` keeps the state of a list that leaves, and `selectable` tells a screen reader which tab is chosen |
| How it is proven | `RendererTest`, in a window 360 dp wide with words twice as large                                    | `RendererTest`: away and back, and the end of the list                                                                                                                   |
| How it is judged | By eye: the buttons                                                                                  | By eye: the chosen tab                                                                                                                                                   |

| Contract line    | Words                                                                                            | An action                                                                                                                                                  |
| ---------------- | ------------------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show a title, a label, a subtitle or a detail                                                    | Show something to tap                                                                                                                                      |
| Given            | The words and their `Lettering`                                                                  | An `Action`                                                                                                                                                |
| Can be           | One line or many                                                                                 | Switched on or off, in any role                                                                                                                            |
| Reports          | Nothing                                                                                          | `Tapped`, once, when the finger lifts inside it                                                                                                            |
| Always true      | All words are shown, on as many lines as they need, and read aloud. A title is read as a heading | Switched off or gone, a touch does nothing (P6.1). A finger that leaves it or scrolls reports nothing. It is read as one button: its label, never its icon |
| Relies on        | The app: a detail is a word or two, because the label gets the width it leaves                   | Compose: `clickable` reports a tap only if no one else took the finger, and is announced as disabled when it is. `painterResource` loads the icon          |
| How it is proven | `RendererTest`: titles are headings, and large words are whole                                   | `RendererTest`: role, state, one tap each, and a button that goes under the finger                                                                         |
| How it is judged | By eye: the text styles                                                                          | By hand and by eye: the pressed look and the roles                                                                                                         |

| Contract line    | A switch                                                                                                                                                                                  | A slider                                                                                                                | The finger of both, `sideways`                                                                                                                                                                                                                                |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show something that is on or off                                                                                                                                                          | Show a value on a line                                                                                                  | Take a finger that drags a thumb                                                                                                                                                                                                                              |
| Given            | A `Switch`                                                                                                                                                                                | A `Slider`                                                                                                              | The fingers on the control, and which side is its end                                                                                                                                                                                                         |
| Can be           | On or off, and switched off                                                                                                                                                               | Any value from 0 to 1, and switched off                                                                                 | Undecided, taken, or refused                                                                                                                                                                                                                                  |
| Reports          | `Switched`, once, at a tap or when a drag ends on the other side                                                                                                                          | `Changed`, once, when a drag ends at another value (P3.3)                                                               | How far the finger has come towards the end side, from 0. At its end the last and the furthest travel, and no last one if the system took it away                                                                                                             |
| Always true      | At rest the thumb shows what is described (P3.1), and it travels there from where it is (P5.1). A finger moves it from where it is. Switched off, also under a finger, it reports nothing | The same as a switch. A tap does nothing, and a drag may start anywhere on the line. A screen reader sets it too (P1.7) | It decides once, at the first sample past the touch slop: further sideways than up or down is taken, and all else is left to the list for good (P6.4). A taken finger stays taken until it lifts, whatever a second one does (P6.2). No time decides anything |
| Relies on        | Compose: `toggleable` answers a tap in the row and tells a screen reader the side. An animation starts from the current value and speed                                                   | Compose: `setProgress` lets a screen reader set a value                                                                 | Compose: a list takes a finger back at the first sample left to it, so each one is consumed. A finger taken away comes as a lift already consumed                                                                                                             |
| How it is proven | [`SlidTest`](../ui_renderer/src/test/kotlin/io/github/anastaci1a/localica/ui/renderer/SlidTest.kt): `slid` and `flips`. `RendererTest`: role, state, a tap, a wobble and drags            | `SlidTest`: `slid`. `RendererTest`: drags in both directions, a tap, and a screen reader's value                        | `RendererTest`: sideways then down, down then sideways, a second finger, a lost one, and switched off under it                                                                                                                                                |
| How it is judged | By hand: how the thumb follows and travels                                                                                                                                                | By hand: how the thumb follows                                                                                          | Not by eye                                                                                                                                                                                                                                                    |

When a finger lets go of a switch, `flips` decides:

| What the finger did, counted from where it was taken               | What the switch does                                                                      |
| ------------------------------------------------------------------ | ----------------------------------------------------------------------------------------- |
| It never went half of the way of the thumb                         | That was a tap: it changes, unless the finger left the touch area of the track up or down |
| It did, in either direction, and the thumb ends on the other side  | It changes                                                                                |
| It did, in either direction, and the thumb ends on the side it had | Nothing                                                                                   |

A thumb caught while it travels moves from where it is, and its switch counts from the side that is described.

Every element looks as the [recipe](ui_skin.md#purpose) of its kind says for its group and the surface it lies on. These have none:

| Thing                          | Drawn with                           |
| ------------------------------ | ------------------------------------ |
| The page                       | `materials.content`                  |
| The header bar and the tab bar | `materials.floating` in `shapes.bar` |
| The screen's title             | `text.largeTitle` in `colors.text`   |
| A group's title                | `text.heading` in `colors.quiet`     |

## Usage

An app keeps its state, describes it as a screen and answers each event with a new state:

```kotlin
setContent {
    var state by rememberSaveable { mutableStateOf(State()) }
    Renderer(catalogue(state), PlainSkin) { state = next(state, it) }
}
```

The [contributor instructions](../AGENTS.md#before-you-hand-in) say how to run the device tests.

## Interface

| Name       | What it is                      |
| ---------- | ------------------------------- |
| `Renderer` | The one composable an app calls |

## Dependencies

- [`ui_spec`](ui_spec.md), for the screens it shows and the events it reports.
- [`ui_skin`](ui_skin.md), for the look.
- [`skin_android`](skin_android.md), only for the device tests, which need a skin to draw with.

## Outputs

An Android library. It draws the screen, reports events to the app and hands on `ui_skin`.
