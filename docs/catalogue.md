# Catalogue

The demo app, shown on the phone as Localica Catalogue. It installs beside the old Localica and opens to its Controls screen.

## Purpose

The catalogue is where the UI system is held and judged. Its screens are described in `Catalogue.kt`, `Opens.kt`, `Glass.kt` and `Pace.kt` with the types of [`ui_spec`](ui_spec.md). The application holds the pictures. The activity keeps the state and lets the [renderer](ui_renderer.md) show them in the [plain skin](skin_android.md), or in the [glass skin](skin_glass.md) while "Glass" on the Controls tab is on.

It has four tabs. Controls holds every plain control, with a slider of each sort. Beside each slider a text shows its value, also while it is dragged, and Sync is available only while Wi-Fi is on.

Items is one list of 50,000 rows, to feel the scrolling and to measure it. The slider above the list has steps. It sets one to four columns, also while it is dragged.

Each item has a picture of its own. They come from 300 files that take turns, and the app makes a file when it is first asked for. The cells of a picture vary around one main color, which is its preview. About one in seven has no preview, and these do not line up in columns.

Glass is for judging the [floating surface](skin_glass.md) by eye, over the list of Items: a button, a pill, words and a primary action, each also switched off, a card and half a page. One column puts rows below it, and more put pictures there. The plain skin shows its own surface in the same places.

Each piece answers a tap and a hold as its skin does.

"Slow pictures" on the Controls tab makes the app wait before it reads one. The first 150 files then come within the time that the plain skin waits, and the others later. The list opens once while the app runs. To see that again, end the app and switch this on anew.

"Use the phone's animation speed" on the Controls tab is off at first. The slider below it, at 1x at first, then sets how long animations take, from half to five times the time that the skin gives them. The phone's setting has no say, also when it turns animations off. Both are kept when the app is closed.

What only waits does not follow, such as how long a notice stays. Nor do the shimmer over what is not there yet, the ripple of the plain skin and a list that a finger lets go. The lens of the glass skin keeps the time of the clock while a finger [holds it](glass_controls.md#the-stretch).

On every tab the title lies large at the top of the page and moves up with it. In the plain skin it gets smaller and comes to rest in the bar. In the glass skin a small one takes its place there.

A scroll bar shows where the page is, and a finger on its thumb takes the page anywhere.

Opens is for what opens. "Open a sheet" opens a sheet with the Wi-Fi switch and the volume of the Controls tab. "Delete this row" opens a dialog that asks first. "Show two notices" shows one after the other. Five buttons, one in the header, twenty rows and a row in the sheet each open a menu:

| Try                                                   | What to see                                                                                                                                              |
| ----------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Open a sheet                                          | It slides up a short way to the middle of the window and fades in as one piece, and the page dims                                                        |
| Move its switch or its slider                         | They work as on the Controls tab, and a text follows. Controls then shows the same values                                                                |
| "Done" at its bottom, a tap beside it, Back           | It leaves the same way                                                                                                                                   |
| Close with a question                                 | A dialog opens over the sheet. Back closes the dialog first and then the sheet                                                                           |
| Close, in that dialog                                 | The sheet closes and takes the dialog along                                                                                                              |
| Delete this row                                       | A dialog slides up a short way at the bottom and fades in as one piece, and the page dims                                                                |
| Cancel, a tap beside it, Back                         | It leaves the same way                                                                                                                                   |
| Its buttons                                           | Two of equal width share the row. "Close" in the sheet's dialog is filled, and "Delete" is gray with red words                                           |
| A tap beside it while it comes                        | It turns round where it is, with its speed                                                                                                               |
| A tap on the row while it leaves                      | It opens again from where it is                                                                                                                          |
| Delete                                                | The dialog closes, the row is gone, and a notice comes up at the bottom. It leaves after four seconds, or later if the phone is set to give more time    |
| Slide that notice down or to a side, also from "Undo" | It follows the finger, leaves that way, and the row stays gone. After a short slow slide, or up, it is back                                              |
| Rest a finger on it                                   | It waits, and its time starts anew when the finger is gone                                                                                               |
| Undo in the notice, or "Bring the row back"           | The row is there again, and the notice leaves                                                                                                            |
| The page, a tab or a menu while a notice waits        | They answer, and the menu stays open when the notice leaves                                                                                              |
| Show two notices                                      | One comes, and after its time, a slide or a tap on its words a second in its place                                                                       |
| Open a sheet while a notice waits                     | Its last line stays above the notice, and both answer                                                                                                    |
| A button, a row high on the page, a row low on it     | A menu opens beside it, below if there is room and else above, always inside the window                                                                  |
| Sort by                                               | The items change in the same box. "Back" lies where "Sort by" was, so one spot leads in and out                                                          |
| An item                                               | The menu closes, and a text under "Delete this row" names the item                                                                                       |
| A tap beside a menu                                   | It only closes                                                                                                                                           |
| A tap on its row while it closes, or on another row   | It opens again, or closes while the other menu opens                                                                                                     |
| The largest text in a short window                    | The title and the buttons stay, and what is between them scrolls. The two buttons of a dialog lie one on the other if their words are too long for a row |

| Contract line    | The described screens                                                                                                                                                                                                                                       |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | `catalogue` describes the whole app, and `next` answers an event                                                                                                                                                                                            |
| Given            | `catalogue` a `State`; `next` a `State` and an event                                                                                                                                                                                                        |
| Can be           | Any `State`: the chosen tab, five switches, four sliders from 0 to 1, the pace of animations, the count of taps, whether the sheet is open, whether a dialog asks, whether the row is gone, which notice shows and what was last chosen in a menu           |
| Reports          | `next` returns the new `State`                                                                                                                                                                                                                              |
| Always true      | No screen has a problem. A pick, switch or slider that reports is described as it reported. Reset returns to the first state. What opens closes again, and a sheet takes its dialog along. A notice ends when it is dismissed or tapped, and closes nothing |
| Relies on        | [`problems`](ui_spec.md#purpose) for what a well-formed screen is                                                                                                                                                                                           |
| How it is proven | [`CatalogueTest`](../catalogue/src/test/kotlin/io/github/anastaci1a/localica/catalogue/CatalogueTest.kt)                                                                                                                                                    |
| How it is judged | By reading: the code says what is on a screen and nothing about its look                                                                                                                                                                                    |

| Contract line    | `CatalogueActivity`                                                                                                                                                                                                                                                                                                                                                                                   | `CatalogueApplication`                                                                                                                                                |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Keep the `State` and show its screen, edge to edge, and set how long animations take                                                                                                                                                                                                                                                                                                                  | Hold the `Pictures` and read them from files                                                                                                                          |
| Given            | The events of the renderer                                                                                                                                                                                                                                                                                                                                                                            | The number of an item and the pixels its place needs                                                                                                                  |
| Can be           | Any `State`                                                                                                                                                                                                                                                                                                                                                                                           | Any picture in memory, in a file or not made yet, and slow or not                                                                                                     |
| Reports          | Nothing                                                                                                                                                                                                                                                                                                                                                                                               | A picture, or none if its file cannot be read                                                                                                                         |
| Always true      | The screen shown is that of the `State`, and each event is answered at once (P3.2). A change between light and dark keeps the `State`, and closing the app keeps the speed. One `MotionDurationScale` sets the speed of all animations. The system alone sets the frame rate, because asking for one costs time in every frame                                                                        | The pictures outlive the activity. Four files at most are read at once. A picture is never smaller than its place, unless its file is                                 |
| Relies on        | Compose: `rememberSaveable` keeps a serializable value when the activity is made anew. `createLifecycleAwareWindowRecomposer` does not follow the phone if it is given a scale, and an animation reads the scale in every frame. The activity library: `enableEdgeToEdge` draws behind the system bars. Compose: its view reads the experimental `isAdaptiveRefreshRateEnabled` once, when it is made | Android: `memoryClass` is the memory of one app. `inSampleSize` halves a picture while it is read. `prepareToDraw` takes a picture to the GPU before a frame draws it |
| How it is proven | Not by a test                                                                                                                                                                                                                                                                                                                                                                                         | Not by a test                                                                                                                                                         |
| How it is judged | By hand on a phone: the count of taps, before and after a change of the setting, and a sheet at each speed, also with the phone's animations off                                                                                                                                                                                                                                                      | By hand on a phone, in the list of 50,000                                                                                                                             |

## Usage

Building needs JDK 17 and an Android SDK with platform 36. Run from the repository root:

```sh
./gradlew assembleRelease
```

The APK is `catalogue/build/outputs/apk/release/catalogue-release.apk`. It is minified and not debuggable.

The release build is signed with the key that the environment names. Without `LOCALICA_RELEASE_KEYSTORE` it is signed with the debug key.

| Variable                             | Holds                     |
| ------------------------------------ | ------------------------- |
| `LOCALICA_RELEASE_KEYSTORE`          | Path of the keystore file |
| `LOCALICA_RELEASE_KEYSTORE_PASSWORD` | Password of the keystore  |
| `LOCALICA_RELEASE_KEY_ALIAS`         | Alias of the key          |
| `LOCALICA_RELEASE_KEY_PASSWORD`      | Password of the key       |

CI takes the last three from secrets of the same names. It writes the keystore file from the secret `LOCALICA_RELEASE_KEYSTORE_BASE64`.

## Interface

The catalogue offers no commands and no public names to other owners. Its application id is `io.github.anastaci1a.localica.catalogue`, and it runs on Android 8 (API 26) and later.

## Dependencies

- [`ui_spec`](ui_spec.md), for the types its screens are written in.
- [`ui_renderer`](ui_renderer.md), which shows them.
- [`skin_android`](skin_android.md) and [`skin_glass`](skin_glass.md), for their look.

## Outputs

A release APK. CI uploads it as the artifact `localica-catalogue`.
