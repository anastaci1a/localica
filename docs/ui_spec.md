# Screen description

The language in which an app says what is on a screen. It is plain Kotlin data, knows nothing about Compose or music, and has no field for a size, a color, a material or a movement.

## Purpose

A screen is a value (P1.1 of the [principles](principles.md)). It has areas, an area has groups, and a group has elements. The group decides how its elements look, so an `Action` is a button in a toolbar and a row in a list or a section.

The preview of a picture is no look: it is a part of what the picture shows, as its pixels are. The skin still decides what is made of it.

| Contract line    | The description                                                                                                                                                                                                                                                                                    |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say what is on a screen and what each thing is called                                                                                                                                                                                                                                              |
| Given            | Ids, words, icons, names and preview colors of pictures, and values from the app                                                                                                                                                                                                                   |
| Can be           | A screen with a header, content and what floats over it, or one with a tab bar, what floats on every tab, and the chosen tab's screen inside. The one that shows may open a further page, which may open the next, or a sheet or a dialog, and the sheet a dialog. The outermost may hold a notice |
| Reports          | An `Event` when a finger is done, none while it moves (P3.3), and one when a notice is to go                                                                                                                                                                                                       |
| Always true      | It names no look. A slider's value lies between 0 and 1, and one option of a choice is chosen. A part appears at most once, and only on a kind that has it                                                                                                                                         |
| Relies on        | The app: an id names the same thing every time (P4.1), each icon it names has a drawing, a picture that changes gets a new name, and each event is answered                                                                                                                                        |
| How it is proven | By the types. `Group`, `Element` and `Event` are sealed, parts and areas are named fields, the content, a header, a toolbar and a tab bar take only what belongs there, and the constructors of a slider and a choice refuse other values                                                          |
| How it is judged | By reading a screen: [`Catalogue.kt`](../catalogue/src/main/kotlin/io/github/anastaci1a/localica/catalogue/Catalogue.kt) says what is there and nothing else                                                                                                                                       |

A `Section` holds rows that belong together, as in settings. It may have a title above them and a `description` below them, and says no more. An `ElementList` is for the things a person has, such as songs. So each [skin](ui_skin.md#the-default-recipes) can show the two in its own way.

A list may have `columns`: how many of its elements are side by side. At 1 they are rows, above that they are tiles. The number is live, so the page follows while a finger moves the slider that sets it.

The number is a setting of the person, not a design of the screen, so it names no look (P1.1). How wide a tile is follows from the window. No type prevents a fixed number: it would be a fault of the app, like a look in words.

A group in `floats` stays in front of the content while that scrolls, such as a button that is always at hand. If it is no toolbar, its title and its description are not shown.

A screen says with `opens` what lies open over it or which page comes next. How a [sheet or a dialog](opening.md) and a [further page](ui_renderer.md#further-pages) come and go is up to the renderer.

A screen with a tab bar says in `floats` what is there on every tab, such as a small player. The screen inside says what floats on its own tab alone.

| Contract line    | What a screen opens: `Presentation`                                                                                                                                                                                                                                          |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say which screen lies over this one, or takes its place                                                                                                                                                                                                                      |
| Given            | The screen it `shows`. For a sheet or a dialog also its [final actions](opening.md#title-content-and-final-actions): the word for what closes it without a result, `cancel`, and the action that gives one, `confirm`, if there is one                                       |
| Can be           | A `Sheet`, a `Dialog` or a `Further` page. Where the first two rest is the skin's choice                                                                                                                                                                                     |
| Reports          | `Dismissed` with the id of the opened screen when it is asked to close: by its `cancel`, by a tap beside a sheet or a dialog, by a finger that pulls a sheet down, by Back, by the button for it on a further page, or by a screen reader. `Tapped` with the id of `confirm` |
| Always true      | It is open for as long as it is described, and nothing else closes it (P3.1). A screen opens one thing at most, and what a screen opens goes with it (P3.4)                                                                                                                  |
| Relies on        | The app: it answers `Dismissed` by the id, for the same one can come twice. If it does not, the thing stays and Back does nothing else                                                                                                                                       |
| How it is proven | By the types and by the rules of `problems` below                                                                                                                                                                                                                            |
| How it is judged | By reading a screen                                                                                                                                                                                                                                                          |

The outermost screen says with `notice` that something worked. It is not one of the things a screen `opens`, because it blocks nothing and can be there together with one of them.

| Contract line    | `Notice`                                                                                                                                                     |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Job              | Say in a few words that something worked, and offer to take it back (P7.4)                                                                                   |
| Given            | An id, a title, perhaps one `Action`, and whether its words answer a tap                                                                                     |
| Can be           | With an action or without, and with words that answer or not                                                                                                 |
| Reports          | `Tapped` with the id of its action, or with its own if its words answer. `Dismissed` with its own id when its time is up or someone sent it away             |
| Always true      | There is one for the whole app (P4.5). It is there for as long as it is described (P3.1). Its time is counted once for its id, however often it is described |
| Relies on        | The app: it answers `Dismissed`, or the notice stays. Another notice has another id                                                                          |
| How it is proven | By the type, by the rules of `problems` below, and by the [renderer's tests](opening.md#a-notice)                                                            |
| How it is judged | By reading a screen                                                                                                                                          |

An `Action` may have a `menu`: a list of actions. A tap on it then opens the menu, and the app hears only the item that was chosen. It cannot open the menu or see that it is open (P3.1).

An `Action` says `further` if a tap leads to a further page. That is a statement about the tap, as its menu is. The app still opens the page itself, and only its own tests can tell if it does.

The [skin](ui_skin.md#purpose) decides whether a row shows it. A tile, a button and an item of a menu never do.

An item may have a menu of its own, a submenu. The [renderer](opening.md#a-menu) decides where a menu lies and how it changes.

A `Choice` is one value of several, as in settings: its `options`, and the place of the `chosen` one. The app hears `Chosen` with the place of another option, and nothing if the same one is chosen again. How the options are offered is not said, so it names no look (P1.1).

A `Pick` is one thing of a group that is always in view, such as a tab. A `Choice` is one element with one label, and holds its options itself.

A slider has a `Sort`, which says what its value is. How it answers a finger, and that only `Progress` has a thin track, is the same in [every skin](ui_renderer.md#purpose). The [skin](ui_skin.md#purpose) gives both thicknesses and the rest of the look.

| `Sort`     | Its value is                    |
| ---------- | ------------------------------- |
| `Value`    | Any plain value, as in settings |
| `Level`    | A level, such as a volume       |
| `Progress` | A place in something that plays |

A slider with `steps` is one of these with that many steps from 0 to 1, and not a sort of its own.

| Contract line    | A live value: `Live` and `Following`                                                                                                                                          |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say what follows from a slider or a switch at every moment                                                                                                                    |
| Given            | The slider or the switch as it is described, and a function of its value or its side                                                                                          |
| Can be           | `Live`: anything that is computed. `Following`: an element, of which all but the id may follow                                                                                |
| Reports          | Nothing. A backend does not hear a volume while it is dragged yet. That comes with the backend                                                                                |
| Always true      | It follows from the finger's value, or from the described one when no finger has the control. A switch is on the side its thumb is on                                         |
| Relies on        | The app: the function only computes, and what it gives is an ordinary element with the same id every time                                                                     |
| How it is proven | [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt): a text beside a slider, and a row that depends on a switch |
| How it is judged | By eye: what follows, and the thumb, together                                                                                                                                 |

`problems` finds what the types cannot rule out.

| Contract line    | `problems`                                                                                                  |
| ---------------- | ----------------------------------------------------------------------------------------------------------- |
| Job              | Say what is wrong with a screen                                                                             |
| Given            | A `Screen`                                                                                                  |
| Can be           | Empty, or a list of sentences                                                                               |
| Reports          | One sentence for each fault                                                                                 |
| Always true      | An empty answer means that every rule below holds, on the screen, on those inside it and on the opened ones |
| Relies on        | The app: an element that follows is what it is at rest. Only its id and its label are checked, not its kind |
| How it is proven | [`ProblemsTest`](../ui_spec/src/test/kotlin/io/github/anastaci1a/localica/ui/spec/ProblemsTest.kt)          |
| How it is judged | Not by eye                                                                                                  |

1. An id is used once: by a screen, a group, an element, an item of a menu or a notice.
2. No label and no option is blank, and no title of a screen or a notice.
3. Exactly one pick of a tab bar is selected.
4. Only a tab bar holds picks.
5. A screen with a tab bar has no header and no content, because they would not be shown.
6. Only one list of a screen has columns.
7. A screen with a tab bar opens nothing. The one inside does.
8. A sheet or a dialog holds only content: no header, no tab bar and nothing that floats. A further page has no tab bar.
9. A sheet opens only a dialog, a dialog nothing. In both, `cancel` is not blank and no element is primary. `confirm` is primary, or destroys in a dialog.
10. Only the outermost screen holds a notice.
11. An item of a submenu has no menu, and neither has an action in a dialog or a notice, or a `confirm`. A dialog holds no choice.
12. In one menu every item has an icon, or none has an image.
13. The id a group gives for a place is the id of the element there.

## Usage

An app builds a screen from its state and answers each event with a new state.

```kotlin
fun settings(wifi: Boolean) =
    Screen(
        id = Id("settings"),
        title = "Settings",
        content =
            listOf(
                Section(
                    id = Id("network"),
                    elements = listOf(Switch(Id("wifi"), "Wi-Fi", selected = wifi)),
                    title = "Network",
                    description = "Without Wi-Fi the app uses what is on the phone.",
                )
            ),
    )
```

What depends on a control follows it while a finger moves it:

```kotlin
val wifi = Switch(Id("wifi"), "Wi-Fi", selected = true)
val sync = Following(Live(wifi) { Switch(Id("sync"), "Sync", selected = false, enabled = it) })
```

A dialog is open while the state says so, and `Dismissed` changes the state:

```kotlin
val question = Screen(Id("question"), "Forget this network?")
val opens = Dialog(question)
```

Further pages are open in the same way, each by the one before it:

```kotlin
val album = Screen(Id("album"), "An album")
val artist = Screen(Id("artist"), "An artist", opens = Further(album))
val opens = Further(artist)
```

A notice is there while the state says so, and `Dismissed` changes that too:

```kotlin
val notice = Notice(Id("forgotten"), "The network is forgotten", Action(Id("undo"), "Undo"))
```

An action with a menu needs no state. `Tapped` names the chosen item:

```kotlin
val delete = Action(Id("row.delete"), "Delete", role = Role.Destructive)
val row = Action(Id("row"), "A song", menu = listOf(delete))
```

A choice is described with the option that is in force, and `Chosen` brings the place of another:

```kotlin
val quality = Choice(Id("quality"), "Quality", options = listOf("Low", "High"), chosen = 1)
```

A test of the app runs `problems` over each of its screens:

```kotlin
assertEquals(emptyList<String>(), problems(settings(wifi = true)))
```

A group's elements may be any `List`. For many thousand things an app gives one that builds an element when it is asked for it. It then also gives `idAt`, because a page asks for the ids of hundreds of places that are not in view. `problems` reads every element, so it belongs in a test.

## Interface

| Name           | What it is                                                                                                                                                     |
| -------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `Id`           | The name of one thing                                                                                                                                          |
| `Image`        | What an action shows beside its words: one of the two below                                                                                                    |
| `Icon`         | An icon, named by what it means                                                                                                                                |
| `Picture`      | What the app reads when it is asked for, such as a cover. Only the app understands its name. It may bring a color for its place while it is [read](loading.md) |
| `Screen`       | A title, a header of toolbars, content, what floats over it, perhaps a tab bar as navigation, what it opens, and perhaps a notice                              |
| `Presentation` | What a screen opens                                                                                                                                            |
| `Sheet`        | A large opened screen                                                                                                                                          |
| `Dialog`       | A small opened screen                                                                                                                                          |
| `Further`      | A further page, in the place of the screen that opens it                                                                                                       |
| `Notice`       | Words that something worked and may answer a tap, and perhaps one action                                                                                       |
| `Group`        | Elements that belong together: one of the four below                                                                                                           |
| `PageGroup`    | A group that can lie in the content or float over it: a list, a section or a toolbar                                                                           |
| `ElementList`  | Any elements but picks, perhaps with columns                                                                                                                   |
| `Section`      | Any elements but picks, with a title and a description if it needs them                                                                                        |
| `Toolbar`      | Actions, in the header, in the content or over it                                                                                                              |
| `TabBar`       | Picks, and the screen of the chosen one inside                                                                                                                 |
| `Element`      | One thing in a group: one of the seven below                                                                                                                   |
| `Action`       | Something to tap, perhaps with a menu, or leading to a further page. Reports `Tapped`                                                                          |
| `Switch`       | On or off by itself. Reports `Switched`                                                                                                                        |
| `Pick`         | One of its group. Reports `Tapped`                                                                                                                             |
| `Choice`       | One of several options, with a label. Reports `Chosen`                                                                                                         |
| `Slider`       | A value from 0 to 1, with a sort and perhaps steps. Reports `Changed`                                                                                          |
| `Text`         | Words to read. Reports nothing                                                                                                                                 |
| `Following`    | An element that follows a slider or a switch                                                                                                                   |
| `Live`         | What follows from a slider or a switch                                                                                                                         |
| `Sort`         | What the value of a slider is: a plain value, a level or a progress                                                                                            |
| `Role`         | What an action means: normal, primary or destructive                                                                                                           |
| `Event`        | What the app hears: one of the five below, with the id of its element, of the opened screen or of the notice                                                   |
| `Tapped`       | An action, an item of a menu or a pick was tapped                                                                                                              |
| `Switched`     | A switch was set to the other side                                                                                                                             |
| `Changed`      | A slider was set to another value                                                                                                                              |
| `Chosen`       | Another option of a choice was chosen                                                                                                                          |
| `Dismissed`    | An opened screen was asked to close, or a notice is to go                                                                                                      |
| `problems`     | The rules a screen breaks                                                                                                                                      |

## Dependencies

None.

## Outputs

A Kotlin library without Android. It writes and reports nothing by itself.
