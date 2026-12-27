# Plain Android skin

The skin that looks like a plain Android app, in light and dark. It gives the six basics of the [skin contract](ui_skin.md) and no recipe, so everything else follows from the default ones.

## Purpose

`PlainSkin` shows the UI system without a look of its own. Its surfaces are flat, its values are Material's, and what opens and the title of the header take the default way. Material has no scroll bar for Android, so the thumb has the sizes of its drag handle, and the bar stays as long as a tooltip.

What opens has the color of the bars, and a menu can lie on a sheet or on a bar. An outline tells them apart, in both tones: a sheet, a dialog and a menu each have one, a bar and a button none.

It has the color `outline` and the width of the line around Material's text field. Material's container colors are too close to each other to show an edge, and its shadow does not show in dark.

The outline belongs to the thing at rest. On the way the thing is cut to its box, so the outline shows only at the sides that are not cut.

| Contract line    | `PlainSkin`                                                                                                                                                                                                                                                                          |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Job              | Give the six basics from Material 3                                                                                                                                                                                                                                                  |
| Given            | The tone of the phone                                                                                                                                                                                                                                                                |
| Can be           | Light or dark                                                                                                                                                                                                                                                                        |
| Reports          | What the [skin contract](ui_skin.md#purpose) names                                                                                                                                                                                                                                   |
| Always true      | Each color, text style and number is a public default of Material 3 1.4.0 or copied from the Material name beside it. The shapes of controls and bars are Compose's, and a control's corner is half of `touch`, so a tall button keeps its words whole. No number is invented (P8.3) |
| Relies on        | Material: its ripple can be made outside composition, and is black in both tones unless it is given a color. The skin gives it the text's color. It keeps inside a rectangle by itself                                                                                               |
| How it is proven | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt) runs every recipe it can give                                                                                                                                         |
| How it is judged | By eye on a phone: both tones, the text styles, the pressed look, the movement, the sheet, the dialog, the menu, their outline and the veil, and how long the scroll bar stays                                                                                                       |

## Usage

The skin is one value, handed to whatever draws a screen:

```kotlin
val skin: Skin = PlainSkin
val page = with(skin.materials.content) { Modifier.rest(RectangleShape, null, Appearance(Tone.Light)) }
```

## Interface

| Name        | What it is                                |
| ----------- | ----------------------------------------- |
| `PlainSkin` | The plain skin, a `Skin` without a recipe |

## Dependencies

- [`ui_skin`](ui_skin.md), for the contract it fulfils.
- [`ui_spec`](ui_spec.md), for the group kinds, roles and sorts its test goes through.

## Outputs

An Android library. It hands on `ui_skin` and draws nothing by itself.
