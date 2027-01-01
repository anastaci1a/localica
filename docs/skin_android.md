# Plain Android skin

The skin that looks like a plain Android app, in light and dark. It gives the six basics and four places of the [skin contract](ui_skin.md) and one recipe, that of a control that is not available. Everything else follows from the default ones.

## Purpose

`PlainSkin` shows the UI system without a look of its own. Its surfaces are flat, its values are Material's, and what opens, a further page and the title of the header take the default way.

Material has no scroll bar for Android, so the thumb has the sizes of its drag handle, and the bar stays as long as a tooltip. A notice stays as long as a snackbar.

The arrow that marks a submenu is `KeyboardArrowRight` of Material Icons, under the Apache License 2.0. The arrows of a choice are `UnfoldMore`, and its check mark is `Check`.

A row that leads to a further page has no arrow, and no mark grows with the text. Android's design guide ([a copy](https://iut-fbleau.fr/docs/android/design/patterns/pure-android.html)) said "Avoid them", [Material 1](https://m1.material.io/components/lists-controls.html) says the same, and the rows of Android's own settings have none.

`Close` cancels a sheet in a skin with [signs](ui_skin.md#purpose). This one has words.

No surface has an outline but one track: the colors alternate. What opens on the page is one step of Material's container colors above the bars. What opens over a sheet has the color of the page again. A submenu lies over two surfaces, so it has a color that nothing else has, one step further.

Material's steps are small, so an edge can be faint. In light a menu differs little from a bar, and a submenu from its menu. In dark, so does what opens over a sheet from what is dimmed: a dialog from the sheet and the page, and the part of a menu beside the sheet from the page.

Through what waits runs a sine wave of the text's color, from none to 10 % of it on a gray cover. It is 1.2 widths of the page long and goes over a spot in 0.6 s, from the start side. The maker of the app chose this by eye.

A cover of another color changes by the same amount: the wave goes from the gray to the text's color, and 10 % of it lies on every cover. So a preview is 10 % nearer to the gray while the light runs.

A page waits 0.8 s at most. It then appears from the top at the start side along the diagonals, within 0.3 s.

A sheet, a dialog and a notice hold their buttons `spacing.edge` from the side, and their corners are rounder by as much (P2.9). A sheet lies at the edges of the window, so only its corners at the top are round. A menu has a control's corner, for its rows reach its edge. A bar is square.

A switch and a slider that are not available have the colors of `SwitchTokens` and `SliderTokens`. The track of such a switch that is off has an outline. Their thumbs are opaque, with the color of the page below, so no track shows through.

A picture has 8 everywhere, which is `ShapeDefaults.Small`, and no line. In a tile and on what floats, the gap around it is not the same on both sides, so it keeps its own corner there (P2.9). Material 1.4.0 has a square picture in its lists, and 1.5 adds this corner as the expressive one.

A tile has no surface of its own, so its ripple fills the rectangle of its picture and words, as that of a list item in Material.

| Contract line    | `PlainSkin`                                                                                                                                                                                                                                                                              |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Give the six basics, four places and the look of a control that is not available from Material 3                                                                                                                                                                                         |
| Given            | The tone of the phone                                                                                                                                                                                                                                                                    |
| Can be           | Light or dark                                                                                                                                                                                                                                                                            |
| Reports          | What the [skin contract](ui_skin.md#purpose) names                                                                                                                                                                                                                                       |
| Always true      | Each color, text style and number is a public default of Material 3 1.4.0 or copied from the name beside it, but for the light. The shapes are Compose's and Material's, and a control's corner is half of `touch`, so a tall button keeps its words whole. No number is invented (P8.3) |
| Relies on        | Material: its ripple can be made outside composition, and is black in both tones unless it is given a color. The skin gives it the text's color. It keeps inside a rectangle by itself                                                                                                   |
| How it is proven | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt) runs every recipe it can give, and checks the colors of a control that is not available, that the words of a button stand in a pill and the order in which a page appears |
| How it is judged | By eye on a phone: both tones, the text styles, the pressed look, the movement, the sheet, the dialog, the menu, the notice, their edges and the veil, the light, the order in which a page appears, and how long the scroll bar and a notice stay                                       |

## Usage

The skin is one value, handed to whatever draws a screen:

```kotlin
val skin: Skin = PlainSkin
val page = with(skin.materials.content) { Modifier.rest(RectangleShape, null, appearance) }
```

## Interface

| Name        | What it is                                                                                                                                               |
| ----------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `PlainSkin` | The plain skin, a `Skin`, and the color of its `page`                                                                                                    |
| `mark`      | The shape of a mark from a path around the middle of a square of 24, which can look the other way from right to left. Another skin draws its own with it |

## Dependencies

- [`ui_skin`](ui_skin.md), for the contract it fulfils.
- [`ui_spec`](ui_spec.md), for the roles and sorts its test goes through.

## Outputs

An Android library. It hands on `ui_skin` and draws nothing by itself.
