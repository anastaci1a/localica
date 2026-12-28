# Glass skin

The skin of Apple's glass. So far one surface is glass: the tab bar at rest. The words are in Inter. Everything else is the [plain skin](skin_android.md).

## Purpose

`GlassSkin` lets the tab bar float over the page as a capsule of glass. The glass shows the page below it, blurred, bent at the edge and in other colors, with a line of light along the edge. The chosen tab lies in a capsule of its own, which is no glass.

Its six text styles have the [sizes, line heights and weights of iOS](#the-text-styles), in a [font](#the-font) that is like Apple's.

| Contract line    | `GlassSkin`                                                                                                                                                                                                                                                                                                          |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Give the tab bar the look and the place of Apple's, and the words the size, the weight and the length of Apple's                                                                                                                                                                                                     |
| Given            | The default recipe, the phone's tone, whether the phone asks for solid surfaces, and what lies behind                                                                                                                                                                                                                |
| Can be           | Glass in light or dark, or solid                                                                                                                                                                                                                                                                                     |
| Reports          | What the [skin contract](ui_skin.md#purpose) names                                                                                                                                                                                                                                                                   |
| Always true      | What it does not draw itself is the plain skin's, so no value stands twice. Each number has its source below, and none is rounded. The bar is solid below Android 13 and where the phone asks for that                                                                                                               |
| Relies on        | Android 13: `RuntimeShader`. Compose: a `GraphicsLayer` draws what was recorded in it as often as asked, and records only commands, no pixels. A font that is listed in the weight asked for is drawn as it is, and never made bold. A single line has the height that is set for it only if its style trims nothing |
| How it is proven | `BarsTest` in [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt): the width of the bar, the places of the tabs, the end of the page, and the change of the skin while a page is scrolled                                                              |
| How it is judged | By eye on a phone, in both tones, over words and over pictures, and the font in every text style. The frame time is measured on a phone, in the release build                                                                                                                                                        |

### How glass is drawn

The renderer records the page anyway, once per frame. The material draws from that in two passes:

1. A copy of the page below the bar and 56 around it, at half size, and blurred. 56 is how far the shadow falls.
2. One program over the same area at full size. It bends the copy, colors it, lays the edge light on it, cuts the capsule and adds the shadow.

The second layer is clipped, or Android runs the program over the whole window.

The edge light recolors what is ready below it. That is the color the program has just worked out for the same pixel, so the light needs no pass and no reading of its own. It needs the full size, because its line is 1 wide.

The mark of the chosen tab is no pass. It recolors the glass below it by blending. A mark that reads the glass as a layer makes the program run twice in a frame.

### Where the values come from

Two sources, and the second wins where they differ. "Model" is a row of the [model of the glass](https://github.com/anastaci1a/liquid-glass). "Reading" is what was read from iOS 26 (23G90) after it. A length there is taken as a dp here. M is the shorter side of the bar, 62.

| What                | Value                                                           | Source                                    |
| ------------------- | --------------------------------------------------------------- | ----------------------------------------- |
| Height, corners     | 62, a capsule                                                   | Reading                                   |
| Margin              | At least 21 at the sides and the bottom, in the middle          | Reading                                   |
| Width, up to 3 tabs | 112 + 3w for three, where w is the widest label and at least 54 | Reading                                   |
| Width, 4 or more    | The whole room between the margins                              | Reading                                   |
| A tab               | 54 high, w + 40 wide, 4 from the edge, 8 over the next          | Reading                                   |
| Chosen tab          | A color matrix per tone, met on gray by blending                | Reading                                   |
| Blur                | One Gaussian at half size, by density                           | Model: 2.1.2, as fitted in S1b for M = 48 |
| Inner bend          | 0.25 M high, −0.8 M far                                         | Model: 2.1.3                              |
| Outer bend          | 0.125 M high, 0.2 M far, a share of 0.3                         | Model: 2.1.4                              |
| Face and fill       | Multiplied into one line per tone                               | Model: 2.1.5, 2.1.6                       |
| Edge light          | Its line, its fall, its two directions and its colors           | Reading, instead of 2.1.11                |
| Shadow              | 8 down, 48 around, only in light                                | Model: 2.1.8, 2.1.9, S1b                  |
| Solid bar           | 0.98 in light and 0.08 in dark                                  | Model: 2.1.21a                            |

### The text styles

Each style is the one iOS 26 (23G90) uses for the same words, at its default text size. Size and line height are in sp, so they grow with the text size of the phone. The spacing is in em, and makes a line of Inter as long as Apple's. All values are from the reading.

| Style        | Size, line height | Weight | Spacing | On iOS                           |
| ------------ | ----------------- | ------ | ------- | -------------------------------- |
| `largeTitle` | 34, 41            | 700    | 0.0019  | The large title of a page        |
| `title`      | 17, 22            | 600    | −0.0109 | The title in a bar               |
| `heading`    | 17, 22            | 600    | −0.0109 | The header of a section          |
| `body`       | 17, 22            | 400    | −0.0207 | The title of a row               |
| `label`      | 17, 22            | 500    | −0.0158 | A button in a bar or in an alert |
| `caption`    | 15, 20            | 400    | −0.0156 | The second line of a row         |

Half of the room that is left over in a line lies above the letters and half below, as on iOS. Inter's capitals then stand in the middle of the line.

### The font

Inter is one variable file, unchanged from its release. The license lies in the assets, so every app with this skin carries it.

| What    | Value                                                                                         |
| ------- | --------------------------------------------------------------------------------------------- |
| Release | [Inter 4.1](https://github.com/rsms/inter/releases/tag/v4.1), `Inter-4.1.zip`                 |
| Font    | `InterVariable.ttf` there, `res/font/inter.ttf` here                                          |
| SHA-256 | `4989b125924991b90d05b2d16e0e388c48f7d5bb8b30539bbf9c755278d0ccaf`                            |
| License | SIL Open Font License 1.1, `LICENSE.txt` there, `assets/inter/LICENSE.txt` here               |
| Axes    | `wght` from 100 to 900, and `opsz` from 14 to 32. Italics are another file, which is not here |

A style has the font in its own weight, and in 700 for the phone's bold text.

Neither Android nor Compose sets the optical size, so each style sets it to its own size, times the text size of the phone. The title of a page is laid out once, in `title`, and keeps that cut, weight and spacing while it is large.

### What is open

Each of these has the plainest value until it is known:

- The width of a label is that of its words here, not of Apple's button.
- The edge light is cut at white, as on a screen without headroom (G12, G18).
- There is no scroll edge effect under the bar.
- The blur was fitted for M = 48 and is used for 62 (G15). The size and the variant are taken as automatic and regular (G16).
- Glass keeps the tone of the phone and does not follow what lies below it (G3).
- The corners are round, without Apple's smoothness of 6.
- The bottom margin counts the phone's own bar as Apple's home allowance.
- The words have the colors of the plain skin.
- Only the size of `largeTitle` is drawn, so the large title is semibold.
- The large title reaches up to 6 into the first row, and its letters can touch that row from about 1.5 times the text size on.
- Apple's tab is 10 and medium below an icon, and its button on a page is regular, at 17 or 15. Both have `label` here.
- The title of a dialog is regular, and a value in a row is 15. Apple's are semibold and 17.
- The spacing was read for English, at the default text size.
- With the bold text of Android 12 and later, Compose adds 300 to the weight twice, so the words are at 900.
- Compose keeps a font while the app runs, so another text size of the phone changes the cut only after a new start.
- The mark of the chosen tab has no blur, and over strong colors it is up to 16 of 255 off.

## Usage

The skin is one value, and can be changed while the app runs:

```kotlin
Renderer(screen, if (glass) GlassSkin else PlainSkin, pictures) { state = next(state, it) }
```

## Interface

| Name        | What it is                                                |
| ----------- | --------------------------------------------------------- |
| `GlassSkin` | The plain skin in Inter, with a floating tab bar of glass |

## Dependencies

- [`ui_skin`](ui_skin.md), for the contract it fulfils.
- [`skin_android`](skin_android.md), for everything but the glass and the words.

## Outputs

An Android library. It hands on `ui_skin`, brings the font with its license, and draws only where a surface of glass is shown.
