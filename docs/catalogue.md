# Catalogue

The demo app, shown on the phone as Localica Catalogue. It installs beside the old Localica and opens to its Catalog screen.

## Purpose

The catalogue is where the UI system is held and judged. Its screens are described in `Catalogue.kt`, `Opens.kt` and `Settings.kt` with the types of [`ui_spec`](ui_spec.md). The application holds the pictures. The activity keeps the state and lets the [renderer](ui_renderer.md) show them in the [plain skin](skin_android.md) or the [glass skin](skin_glass.md).

It has two tabs. Catalog is one list of 50,000 items in one to four columns, to feel the scrolling and to measure it. Everything that opens starts from there, but for the mini player, and most of it is made up.

Each item has a picture of its own. They come from 300 files that take turns, and the app makes a file when it is first asked for. The cells of a picture vary around one main color, which is its preview. About one in seven has no preview, and these do not line up in columns.

A few buttons float over the list, and a made-up mini player over both tabs, for judging the [floating surface](skin_glass.md) by eye. One column puts rows below them, and more put pictures there. The plain skin shows its own surface in the same places.

| Try                                                           | What to see                                                                                                                                                                                                                      |
| ------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| "Star", the round button over the list                        | Its menu flows out of it as one piece of glass, and back into it. A second tap turns it round. The items do nothing                                                                                                              |
| The eye in the header                                         | The sheet "View" slides up. It holds every plain control but those of the player, and in the glass skin scrolls under its bar, with an X and a check mark. In the plain skin it has the words "Cancel" and "Apply" at its bottom |
| Its controls                                                  | A text follows a slider also while it is dragged. Sync is available only while Wi-Fi is on. The page behind stays as it is                                                                                                       |
| "Apply", or the check mark                                    | It is off while nothing differs from what is in force. It closes the sheet, and the page changes                                                                                                                                 |
| "Cancel" or the X, a pull down, a tap beside the sheet, Back  | The sheet closes. With changes a dialog asks first, and Back there returns to the sheet                                                                                                                                          |
| An item with "Its page"                                       | Its page comes. Each of its rows leads to the next, and Back or the button in the header to the one before                                                                                                                       |
| A row, or Back, while a page is on its way                    | It answers, and each page goes on from where it is                                                                                                                                                                               |
| An item with "Its menu"                                       | A menu opens beside it, always inside the window                                                                                                                                                                                 |
| "Special" in it                                               | A submenu opens over the menu, and its title leads back                                                                                                                                                                          |
| "Star" or "Repeat"                                            | A notice says the name. It leaves after four seconds, or later if the phone is set to give more time                                                                                                                             |
| "More"                                                        | A sheet with made-up details of the item. It has "Close", or the X alone                                                                                                                                                         |
| "Delete"                                                      | A dialog asks. Then the item is gone until the app is closed, and a notice offers "Undo"                                                                                                                                         |
| Slide that notice down or to a side, also from "Undo"         | It follows the finger, leaves that way, and the item stays gone. After a short slow slide, or up, it is back                                                                                                                     |
| Rest a finger on it                                           | It waits, and its time starts anew when the finger is gone                                                                                                                                                                       |
| The page, a tab or a menu while a notice waits                | They answer. The menu lies over the notice, whose time stands still                                                                                                                                                              |
| The mini player                                               | The sheet "Now playing" opens, with a playback bar and the volume. Nothing plays                                                                                                                                                 |
| A tap beside a sheet while it comes                           | It turns round where it is, with its speed                                                                                                                                                                                       |
| In the glass skin, slide "View" up by its content             | The sheet grows to the whole height first and turns solid half way, then the content scrolls. Down it goes back the same way                                                                                                     |
| Slide a sheet down by its title, or by its content at the top | It follows the finger. Let go fast or past half of its height, it closes, else it returns                                                                                                                                        |
| The largest text in a short window                            | The title and the last buttons, or the bar, stay, and the rest scrolls. In a sheet it fades below them. Two buttons lie one on the other if their words are long                                                                 |

"Slow pictures" in that sheet makes the app wait before it reads one. The first 150 files then come within the time that the plain skin waits, and the others later. Pictures that are in memory do not come again, so scroll on to see it.

Settings holds what is real. All of it and "Slow pictures" are kept when the app is closed. The skin is the plain one at first, called "Default". "Theme" follows the phone at first, or is always light or always dark. The window that Android shows while the app starts follows the phone all the same.

"Skin settings" below the skin leads to a page with what this skin [offers](ui_skin.md#what-a-skin-offers). If it offers nothing, the row says so and is off, but still says that it leads on. So does each row that opens the page of an item. What is chosen there shows at once and is kept too, for each skin by itself.

"Use the phone's animation speed" is off at first. The slider below it, at 1x at first, then sets how long animations take, from half to five times the time that the skin gives them. The phone's setting has no say, also when it turns animations off.

Both groups there are [sections](ui_spec.md#purpose), as are those of the sheet "View", so each skin shows its look for them.

What only waits does not follow, such as how long a notice stays. Nor do the light in what is not there yet, the ripple of the plain skin and a list that a finger lets go. The lens of the glass skin keeps the time of the clock while a finger [holds it](glass_controls.md#the-stretch).

On both tabs the title lies large at the top of the page and moves up with it. In the plain skin it gets smaller and comes to rest in the bar. In the glass skin a small one takes its place there.

A scroll bar shows where the page is, and a finger on its thumb takes the page anywhere.

| Contract line    | The described screens                                                                                                                                                                                                                                                                                     |
| ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | `catalogue` describes the whole app, and `next` answers an event                                                                                                                                                                                                                                          |
| Given            | `catalogue` a `State` and the options of its skin; `next` a `State` and an event                                                                                                                                                                                                                          |
| Can be           | Any `State`: the chosen tab, the skin, its options, light or dark, the pace of animations, the values of the controls in the sheets, the items that are gone, the pages of items, which every third has in place of a menu, the one thing that is open with its draft or its item, and which notice shows |
| Reports          | `next` returns the new `State`                                                                                                                                                                                                                                                                            |
| Always true      | No screen has a problem. A control that reports is described as it reported. A draft is in force only after "Apply", and its changes are never lost without a question. Undo brings an item back to its place. A notice that ends closes nothing. An item and its menu are built when they are asked for  |
| Relies on        | [`problems`](ui_spec.md#purpose) for what a well-formed screen is                                                                                                                                                                                                                                         |
| How it is proven | [`CatalogueTest`](../catalogue/src/test/kotlin/io/github/anastaci1a/localica/catalogue/CatalogueTest.kt)                                                                                                                                                                                                  |
| How it is judged | By reading: the code says what is on a screen and nothing about its look                                                                                                                                                                                                                                  |

| Contract line    | `CatalogueActivity`                                                                                                                                                                                                                                                                                                                                                                                                                | `CatalogueApplication`                                                                                                                                                |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Keep the `State` and show its screen, edge to edge, in its skin, light or dark, and set how long animations take                                                                                                                                                                                                                                                                                                                   | Hold the `Pictures` and read them from files                                                                                                                          |
| Given            | The events of the renderer                                                                                                                                                                                                                                                                                                                                                                                                         | The number of an item and the pixels its place needs                                                                                                                  |
| Can be           | Any `State`                                                                                                                                                                                                                                                                                                                                                                                                                        | Any picture in memory, in a file or not made yet, and slow or not                                                                                                     |
| Reports          | Nothing                                                                                                                                                                                                                                                                                                                                                                                                                            | A picture, or none if its file cannot be read                                                                                                                         |
| Always true      | The screen shown is that of the `State`, and each event is answered at once (P3.2). A change between light and dark makes the activity anew and keeps the `State`. Closing the app keeps the settings. One `MotionDurationScale` sets the speed of all animations. The system alone sets the frame rate, because asking for one costs time                                                                                         | The pictures outlive the activity. Four files at most are read at once. A picture is never smaller than its place, unless its file is                                 |
| Relies on        | `rememberSaveable` keeps a serializable value when the activity is made anew. `createLifecycleAwareWindowRecomposer` follows the phone only without a scale, and an animation reads the scale in every frame. `applyOverrideConfiguration`, before anything reads the resources, sets the night mode of the theme, of `enableEdgeToEdge` and of Compose. A Compose view reads `isAdaptiveRefreshRateEnabled` once, when it is made | Android: `memoryClass` is the memory of one app. `inSampleSize` halves a picture while it is read. `prepareToDraw` takes a picture to the GPU before a frame draws it |
| How it is proven | Not by a test                                                                                                                                                                                                                                                                                                                                                                                                                      | Not by a test                                                                                                                                                         |
| How it is judged | By hand on a phone: a draft with changes, before and after a turn of the phone, each skin and each look of it light and dark against the phone's setting, also after a new start, and a sheet at each speed, also with the phone's animations off                                                                                                                                                                                  | By hand on a phone, in the list of 50,000                                                                                                                             |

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
- [`ui_skin`](ui_skin.md), for what a skin offers.
- [`skin_android`](skin_android.md) and [`skin_glass`](skin_glass.md), for their look.

## Outputs

A release APK. CI uploads it as the artifact `localica-catalogue`.
