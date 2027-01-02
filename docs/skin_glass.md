# Glass skin

The skin of Apple's glass. All that floats or opens over a page is glass. The words are in Inter, and [switches and sliders](glass_controls.md) have Apple's shapes. All [colors](#the-colors) are those of iOS. Rows and buttons answer [a press](glass_presses.md) as in iOS. Everything else is the [plain skin](skin_android.md).

## Purpose

Glass is one [material](ui_skin.md#purpose) for every size and shape. It shows the page below it, blurred, bent at the edge and in other colors, with a line of light along the edge. All that differs at rest between a small and a large piece follows from its shorter side. Under a finger it [lights up and swells](#under-a-finger).

| Surface                                              | Is                                                                                                                                           |
| ---------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| The tab bar, which floats as a capsule               | Glass                                                                                                                                        |
| A list that [floats](ui_spec.md#purpose) over a page | Glass, with the corners of the plain skin, which make one line a [pill](#the-small-player)                                                   |
| A button that floats, or is in the header            | [Glass](glass_buttons.md) of its own, or one with the icons beside it                                                                        |
| Such a button on a sheet that is not grown           | [Flat glass](#glass-on-glass)                                                                                                                |
| The chosen tab                                       | The glass below it in other colors, so no second glass. Under a finger a [lens](glass_controls.md#the-mark-of-the-tab-bar) of clear glass    |
| A dialog                                             | Glass, which lies and moves as [Apple's alert](glass_alert.md)                                                                               |
| A sheet                                              | Glass, which lies and moves as [Apple's](glass_alert.md#a-sheet), and turns [solid](glass_alert.md#from-glass-to-solid) when it grows        |
| A notice                                             | Glass, with corners as large as in the plain skin, and its travel                                                                            |
| A menu                                               | The same, with [distances and corners](#a-menu) of its own. It [flies out of its button](glass_flight.md) or grows from behind its row       |
| The bar of the header                                | None, so that its buttons and its [title](glass_buttons.md#the-title) lie over the [edge of the page](glass_buttons.md#the-edge-of-the-page) |
| A button that scrolls with its page                  | Flat, in the plain skin's shape, until it is [pressed](glass_presses.md)                                                                     |
| Rows, tiles and the page                             | Never glass, because they are the content                                                                                                    |
| A [section](#sections)                               | A block with round corners: a color of its own on the page and on a solid sheet, and on glass a shade that darkens it                        |
| The thumb of a [scroll bar](#a-scroll-bar)           | Flat, black or white with an alpha                                                                                                           |
| The thumb of a switch or a slider                    | [Clear glass](glass_controls.md#under-a-finger) while it is held                                                                             |

Its six text styles have the [sizes, line heights and weights of iOS](#the-text-styles), in a [font](#the-font) that is like Apple's.

| Contract line    | `glassSkin`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Give what floats or opens the look of Apple's glass, the tab bar its place, and the words the size, the weight and the length of Apple's                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| Given            | The values [kept](ui_skin.md#what-a-skin-offers) for its options. For a surface its shape and size, its tone, whether solid surfaces are asked for, what lies behind, and the finger on it                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                          |
| Can be           | Glass of either [look](#clear-and-tinted), in light or dark, at rest or under a finger, solid, or a sheet between the two                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| Reports          | What the [skin contract](ui_skin.md#purpose) names                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| Always true      | What it neither draws nor colors itself is the plain skin's, so no value stands twice. Each number has its source below, and none is rounded. A surface is solid below Android 13 and where the phone or the [option](#reduce-transparency) asks for that, and then stays still. It takes no touch from what lies on it or a scroll                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| Relies on        | Android 13: `RuntimeShader`; a layer is redrawn when one it shows changes. Layers have 8 bits a color. Compose: a `GraphicsLayer` draws its record as often as asked, and holds pixels only if `Offscreen`. A font listed in the weight asked for is never made bold. A line has its set height only if its style trims nothing                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| How it is proven | [`TouchTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/TouchTest.kt): what follows a finger. [`CornerTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/CornerTest.kt): corners. [`GlassSkinTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/GlassSkinTest.kt): options, colors, player, scroll bar. [`TitleTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/TitleTest.kt): titles. `BounceTest`: bounces. [`ScatterTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/ScatterTest.kt): every gradient. [`FlightTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FlightTest.kt): flight. [`PassingTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/PassingTest.kt): how a tab fades. [`MeltTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/MeltTest.kt): melting. [`FlatGlassTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FlatGlassTest.kt): glass on glass. [`SheetGlassTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/SheetGlassTest.kt): a sheet turns solid. `BarsTest` in [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt): the bar's width, the tabs' places, the page's end, the mark, a shadow, the blur, a new skin |
| How it is judged | By eye on a phone, in both looks and tones, over words and over pictures, and the font in every text style. The frame time is measured on a phone, in the release build                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |

### How glass is drawn

The renderer records [what lies behind](opening.md#what-lies-behind) each surface. The material draws from that:

1. The shadow around the glass, in light only, but for [a lens](glass_controls.md#clear-glass). A small program works it out from the outline.
2. A blurred copy of the page, as far as the glass bends and blurs. It has half the size, and may [share its blur](#one-blur-for-small-glass). A [held lens](glass_controls.md#the-way-to-glass) has none.
3. The glass itself, by one program at full size. It bends the copy, colors it, lays the tint and the edge light on it and cuts the outline.

Glass on a [sheet](glass_alert.md#a-sheet) is drawn smaller with it, and the page below is not. So the glass reads the page in the pixels of the window, and its copy is as sharp as any other.

A copy that is not shared is made anew only for another part of the page, another blur or, in a sheet that turns solid, more or less of its color. So a sheet that a finger lights keeps it while its content scrolls.

While something opens, or a finger slides a notice, the glass is drawn anew in every frame, in the outline and at the place of the moment. So it never lags behind them.

A program is told the size, the corner and the tint of the glass, and the numbers that follow from its shorter side, which a [flight](glass_flight.md#the-rule) mixes. It works out everything else. Where a menu melts with its button, it reads the outline from [a picture](glass_flight.md#the-outline) that is made before the first step.

Every program ends with the scatter, but for that of a copy. A screen has 255 levels, and a soft gradient shows them as bands with straight edges. So each pixel is moved by its own part of a level, in about ten steps and with no picture to read. The pattern stands still while the glass does.

A pixel that is not opaque is moved in how much it covers, and each one by another part in its color, as far as that has room to both sides. An empty pixel and an opaque color that is a level stay as they are.

An even color between two levels becomes a fine mix of both. iOS scatters its other shadows, but not those of glass. Ours are, on purpose.

The color's part shows over any page, the other one by how far the color is from the page. Black and white have no room, so only the other part moves them. A black shadow over a dark page therefore keeps faint bands: there a move would make it weaker.

Android scatters only the colors of a gradient, and nothing of a layer with a program. So a black gradient keeps its bands. The [edge of the page](glass_buttons.md#the-edge-of-the-page) therefore goes through the scatter too, from Android 13 on. So does what scrolls in [a sheet](glass_alert.md#a-sheet), where it fades.

Two do not need it. The light of a page that is [loading](loading.md) is never still. The shadow of a slider's thumb is so narrow that no step is wide. `ScatterTest` finds a new gradient or program, but not a new shadow of Compose.

All glass ends as in iOS, in soft corners, and is a circle only if it is round to its full height and as wide as high. From Android 13 on solid surfaces have them too. The program draws them, and the mark of the chosen tab fills a path of the same outline.

What cuts beside them is round, because Android cuts to a rounded rectangle in the shader, but to a path by a mask, anew in every frame. A round corner reaches up to 0.017 of its radius beyond a soft one: 1.9 pixels at 40 and a density of 2.8.

So the gray of a pressed row reaches up to 0.4 beyond the glass of the small player. Before Android 13 solid surfaces are round as a whole, which is up to 0.5 at the tab bar.

A sheet has other corners at the bottom than at the top. The program is told both, and what lies on the sheet is cut twice, each time to a shape with four equal corners. But Android joins the two into one shape, for which it needs a mask, anew whenever the sheet is drawn.

The third step is clipped to the glass, or Android runs the program over the whole window. The copy ends at the window, so a surface that is partly outside costs only the part in view.

The layer of the program ends at a multiple of 64 pixels, as Android's picture of it does. Beyond what the glass shows lies only the picture of a melt. If it ended sooner, the first glass drawn beyond its right or lower side would make Android translate the program again, for 0.25 seconds.

The edge light recolors what is ready below it. That is the color the program has just worked out for the same pixel, so the light needs no pass and no reading of its own. It needs the full size, because its line is 1 wide.

The mark of the chosen tab is no pass at rest. It recolors the glass below it by blending. A mark that reads the glass as a layer makes the program run twice in a frame.

### Glass on glass

Regular glass that lies in other glass is flat, as in iOS (1.4.11). The glass finds that out by itself, from the nodes around it. No screen, no element and no bar says so.

It is drawn in the same way with [other numbers](#where-the-values-come-from): one even blur and a weaker face. It bends nothing and has no edge light, and its shadow is not drawn at all. Its tint and what a finger does to it stay.

On a page and on a grown sheet the same button is full glass. It changes [as its sheet turns](glass_alert.md#from-glass-to-solid).

With [solid surfaces](#reduce-transparency) it is flat in the same places: in a color of its own, without shadow and edge light. Menus and dialogs lie beside the sheet and not in it, so they are full glass too. A [lens](glass_controls.md#under-a-finger) stays a lens.

### Clear and Tinted

iOS 26 has a setting for the look of its glass, and so has this skin. Clear is there until the other is chosen, as in iOS. Tinted shows less of the page, and its colors twice as strong.

Only the [face](#where-the-values-come-from) of regular glass follows the look. Blur, bends, edge light and shadow stay as they are. So do glass on glass and each [lens](glass_controls.md#clear-glass), which is clear glass in both looks.

Each piece is given its look when it is made, as one `Glaze`: its face, and the radius iOS has for the blur of the smallest and of the largest glass. Glass on glass has one of its own.

[`FormingTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FormingTest.kt) holds both faces to the colors that iOS makes of black, gray, white and a teal.

### Reduce transparency

iOS has a setting that hides more of the page below its glass, and so has this skin. It is off until it is switched on. It stands first, since it decides whether the look can be chosen. The phone's own switch against blur does the same, and either is enough.

All that would be glass is then solid, in [one color](#where-the-values-come-from) over every page. The shadow and the edge light stay, as in iOS, and only the light of a finger goes. This has no look, so that choice is off meanwhile and keeps its value.

- A thumb still becomes a [lens](glass_controls.md#under-a-finger) (2.16.3a).
- The [mark of the tab bar](glass_controls.md#the-mark-of-the-tab-bar) stays a pill.
- A sheet has the same color at every height, with [sections](#sections) that of a grown one. Only its shadow and edge light go when it [turns](glass_alert.md#from-glass-to-solid).

The program of the shadow draws such a surface: its color with the edge light inside the outline, the shadow outside. It runs only along the outline, and one rectangle fills the middle. Both end at whole pixels, or the page would show between them on the way.

Before Android 13 there is no program, so no edge light either. Android 9 to 12 draw the shadow with the surface itself. It is a little lighter at round ends: 231 and not 226 below a button 44 high. Android 8 has such a shadow for words alone. [`SolidEdgeTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/SolidEdgeTest.kt) holds both ways to their colors.

All surfaces change at once, as with another skin. The page stays in its place, and a thumb that is a lens stays one and lands as ever.

The solid color is our own choice. iOS keeps a wide blur, and lets the hue of the page through (2.0.5, 2.1.21a). That would cost as much as glass, and a slow phone would gain nothing.

On a phone that shows only solid surfaces both options change nothing. The skin does not know that and offers them all the same.

### Under a finger

The skin says once which glass answers. No screen and no element does it by itself. What lies on the glass answers [in its own way](glass_presses.md).

| Glass                                       | Answers with                                                                             | Model                     |
| ------------------------------------------- | ---------------------------------------------------------------------------------------- | ------------------------- |
| What floats, the tab bar, a sheet, a dialog | Both lights and the swelling, as one piece                                               | 2.11.1, 2.11.19           |
| A menu                                      | The light around the finger, at half strength, and a stretch from the edge at its button | "Which surfaces", reading |
| A notice                                    | Nothing                                                                                  | "Which surfaces"          |
| A tab                                       | Nothing. The [mark](glass_controls.md#the-mark-of-the-tab-bar) of the bar answers        | 2.16.4                    |

The surface watches the finger from its `rest`, and keeps what it did in its node. Only the first finger counts until all are up. The glass of a menu that closes watches none, and lets go of the one it had. A touch that becomes a scroll goes on as a press.

The glass, its shadow and all that lies on it are drawn larger, around the middle, and the page behind is not. The lights lie over the words, inside the outline. They paint nothing white: a second program makes the colors it finds brighter and stronger.

A menu keeps its top edge in place, or its bottom edge above its button. From side to side it keeps its left edge, its middle or its right edge, whichever is nearest to the button. With the animations of the phone off it stays still.

That program needs the glass and its words in one more layer, two pixels larger than the glass on each side, because Android repeats a layer's last pixels around it. It is there only until the light has faded. A light that still fades when the next one comes costs one more pass. At rest there is neither.

L is the longer side of the glass and M the shorter. "Quick tap" is the reading in [issue 185](https://github.com/anastaci1a/localica/issues/185). A spring is given by its damping and its response in seconds.

| What                  | Value                                                                                                                                                                  | Model           |
| --------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------- |
| Swelling              | L grows by 16, and from L = 120 on by 16 to 4 for M from 44 to 160                                                                                                     | 2.11.3          |
| Pull                  | Longer along the travel, narrower across and shifted along it, each by the travel over 2000, or over 6000 to 24000 from L = 120 on. Inside the glass a quarter of that | 2.11.5          |
| Spring, held          | 0.625 and 0.262. From L = 120 on 0.262 to 0.314 for L from 44 to 160                                                                                                   | 2.11.4          |
| Spring, after         | 0.375 and 0.4. From L = 120 on to 0.6 and 0.36 for L from 44 to 160                                                                                                    | 2.11.4          |
| A menu, pull          | As above, by the travel over 6000. Inside the menu 40 over its width or height of that                                                                                 | Reading         |
| A menu, pulse         | While the finger goes down at the speed v: v/8000 of 50 narrower, of 32 taller, and of 0.7 · 32 lower. In the lower half of the window it gets wider and less tall     | Reading         |
| Its speed v           | That of a spring of 0.548 and 0.574 that follows the height of the finger                                                                                              | Reading         |
| Its scales            | Beyond 0.9 and 1.1 ever less, and never more than 0.067 beyond                                                                                                         | Reading         |
| A menu, springs       | 0.5 and 0.15 held, 0.5 and 0.6 after. A new goal adds 0.016 · (2π / response)² of the way to it to the speed                                                           | Reading         |
| Light over all        | Full, and from L = 120 on full to none for M from 44 to 160                                                                                                            | 2.11.7          |
| Light at the finger   | A disc of R = 0.75 M, at most 80, blurred by a Gaussian of R: 0.393 · exp(−0.39 (r/R)²) at the distance r, within 0.002. Full, and from L = 120 on 0.3 to 0.2          | 2.11.7, 2.11.13 |
| Their colors          | Gray and color of what is there, each times a factor, without a cut at white before the mix                                                                            | 2.11.10         |
| Level q at the finger | Its factors are over 1 − q. q is 0.85 in dark and 0.45 in light, and with a tint 0.7 to 0.25 by its luma to the power of 1.25                                          | 2.11.11         |
| Its limit, in light   | It takes a color at most the share max(its strength, that of the light over all) of the way to white                                                                   | Our own (G95)   |
| From the touch        | The first frame has lights and swelling 1.5 frames on. A lift keeps value and speed, and before that frame nothing shows                                               | Quick tap: 2, 5 |
| They come             | On 1 and 0.1                                                                                                                                                           | 2.11.12         |
| After 50 of travel    | The light at the finger has half its strength and twice its size, on 1 and 0.5                                                                                         | 2.11.14         |
| They leave            | On 1 and 0.5, the one at the finger growing to four times its size                                                                                                     | 2.11.16         |

### Sections

A page of settings is what iOS calls an inset grouped list. "Blocks" is the reading of iOS 26.6.2 and 27.2.1 for them, and where the two differ the value is that of 26. "Gap" is that of the space below a large title in both.

| What                                                 | Value                                                                         | Source                     |
| ---------------------------------------------------- | ----------------------------------------------------------------------------- | -------------------------- |
| Sides of a block, and of the words in it             | The margin of the page each: 16, and 20 in a window wider than 402            | Blocks: 1                  |
| Corner                                               | 26, round. A row in the middle has none                                       | 2.21.10, 2.14.16           |
| Between two blocks without words                     | 17.5 + 17.5                                                                   | Blocks: 2                  |
| From the large title, or that of a sheet, to a block | 0                                                                             | Blocks: 2                  |
| Title                                                | `heading` in `quiet`, its line 20.3 high, with 10 above and 10 below it       | Blocks: 3, 2.14.15, Gap: 2 |
| Description                                          | 13, line 16, weight 400, spacing −0.0062, in `quiet`, 8 above and 6 below it  | Blocks: 3, 2.14.2, 2.14.15 |
| A row                                                | At least 52: 15 above and below a line of 22                                  | Blocks: 4, 2.14.14         |
| Line between two rows                                | 1 pixel, from the words to the margin at the end. None at the ends of a block | Blocks: 4                  |
| Page                                                 | 242 242 247, in dark 0 0 0                                                    | Blocks: 5                  |
| Block on it                                          | 255 255 255, in dark 28 28 30                                                 | Blocks: 5                  |
| Solid sheet with sections                            | 242 242 247, in dark 28 28 30                                                 | Blocks: 5                  |
| Block on it                                          | 255 255 255, in dark 44 44 46                                                 | Blocks: 5                  |
| Block on glass                                       | Black at 0.06, in dark white at 0.06                                          | 2.19.18                    |
| Line                                                 | 60 60 67 @0.12, in dark 84 84 88 @0.5                                         | Blocks: 4                  |

The [veil at the bars](glass_buttons.md#the-edge-of-the-page) has the color of the page, so it is gray here in light.

### Pictures

The values are those of Apple's Music, read from iOS 26 and 27 and not seen on a screen. Each corner is a number of its place, not a share of the size.

| What                         | Value                                                   | In Music                       |
| ---------------------------- | ------------------------------------------------------- | ------------------------------ |
| Corner in a row              | 5                                                       | A song in a list               |
| Corner in a tile             | 8                                                       | The grid of the library        |
| Corner on a list that floats | 5.5                                                     | The small player               |
| Between tiles, across        | 10. In a window from 375 wide 12, from 727 on 20        | The grid of the library, in 26 |
| Between tiles, down          | 20, from the words to the next picture                  | The grid of the library, in 26 |
| Line                         | 1 pixel inside the edge, black @0.1, in dark white @0.1 | The cells of the library       |

The line also lies on a place that waits, as on a missing cover in Music. Nothing here has a shadow, and neither have rows and tiles there.

### The small player

A list that floats is the small player of Music, read from iOS 26 as well. A row in it has these values, and all else is that of a [row](ui_skin.md#purpose):

| What            | Value                                                                   |
| --------------- | ----------------------------------------------------------------------- |
| Height, corners | 48, a pill: two lines of 20 with 4 above and below, and a corner of 24  |
| Picture         | 30, and 8 from the words                                                |
| Sides           | 16                                                                      |
| Lines           | 15, 20, both in `text`: the first at a weight of 500, the second at 400 |

Large text or a longer label makes the list higher, and so do more rows. It then keeps its corner of 24, so nothing is cut.

### A menu

These are Apple's, read from iOS 26 and 27, which agree. Those marked "text" grow with the size of the text, and the others do not.

| What               | Value                                                                                                                                                                   |
| ------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Item               | 42 high: 27 from its top to the baseline and 15 below the last one, text. More lines are 19 apart, text                                                                 |
| Words              | 28 from both sides, and 64 from the start where a column of icons is                                                                                                    |
| Icon               | Its center is 40 from the edge                                                                                                                                          |
| Arrow of a submenu | In the color of the words, [as large as that of a row](#marks), text. The middle of its column is 31 from the edge                                                      |
| Check mark         | In the color of the words, [a path of our own](#marks), text. Its center is 27.67 from the edge, and all words then start at 43                                         |
| Value of a choice  | Gray, at 17. Its [two arrows](#marks) are 4 after it, in the same color                                                                                                 |
| Its button         | 12 before the value with its arrows, 7 above and below, none of it from the row. Its corner is 17, at most half its height                                              |
| Height             | At most 520                                                                                                                                                             |
| Width              | 250 whatever the words are, with arrows or without, and in a submenu. A smaller window makes it narrower                                                                |
| Beside a row       | 16 from it, and 20 from the safe area above and below, on [the side that iOS picks](opening.md#a-menu) ([issue 148](https://github.com/anastaci1a/localica/issues/148)) |
| Ends               | 10 free above the first item and below the last (2.14.7), in a submenu too. Its title lies above them                                                                   |
| Corner             | 32, which is the 22 of a [held item](glass_presses.md#the-values) and the 10 around it                                                                                  |
| New items          | Its size goes to theirs on a spring of 1 and 0.4, given as damping and response in seconds                                                                              |

With letters g times as large, an item is 42g high and its baseline is 27g from its top, so its words stay in the middle. Android makes g 1.38 at its text size 1.5, but a length of 27 in sp only 1.07 times as long. So neither length is in sp.

With smaller letters an item stays 42 high, and its words still lie in the middle.

With letters g times as large, the words beside a check mark start at 28 + 15g, and its center is 14.17 + 13.5g from the edge. At 1.5 that is 50.5 and 34.42, and the arrow of a submenu is 32.5 from the edge.

A [submenu](opening.md#a-menu) is a second glass over the menu. The places in it, the width and the check mark were read from iOS 26.6.2 ([issue 155](https://github.com/anastaci1a/localica/issues/155)). A spring is given as damping and response in seconds:

| What            | Value                                                                                             |
| --------------- | ------------------------------------------------------------------------------------------------- |
| Place           | 12 above its item, but at least 12 from the end at which the menu opened                          |
| Title           | The item in semibold and 62 high, with 10 more above and below and its arrow turned down          |
| Line below it   | 1 high, 24 from both sides, at the top of the 10 above the first item                             |
| The menu behind | 0.97 of its size, shrunk toward the edge at its button, and its shadow and what lies on it at 0.5 |
| It comes        | Its box, its glass and the menu behind on 0.85 and 0.4, its shadow and its items on 1 and 0.2     |
| It goes         | Its box, its glass and the menu behind on 1 and 0.4, its shadow and its items on 1 and 0.5        |

The title stands on its item from the first frame to the last, whole and alone ([issue 192](https://github.com/anastaci1a/localica/issues/192)). The glass of a submenu does not fade: it forms as that of [a button](glass_buttons.md) does, but on the spring of its box. So in the first frame it draws nothing.

Its shadow does not follow the glass, as that of a button does, but the items. A solid surface does not form, and is there at once.

[What a menu grows out of](opening.md#a-menu) is not drawn below it while it is open, but for a row that it rests over, because it would show through the glass (popup model 2.4, 9.3).

### Marks

The arrow of a row that [leads to a further page](ui_spec.md#purpose), the two arrows of a choice and the check mark of a menu are our own paths. Their sizes, angles and lines were read from iOS 26.6.2 ([issue 179](https://github.com/anastaci1a/localica/issues/179), [issue 181](https://github.com/anastaci1a/localica/issues/181), [issue 183](https://github.com/anastaci1a/localica/issues/183)) at 17, the default size of the text.

Marks and columns grow evenly with the text, and the room between them does not.

| What                           | Arrow of a row                                              | Arrows of a choice              | Check mark                             |
| ------------------------------ | ----------------------------------------------------------- | ------------------------------- | -------------------------------------- |
| Drawn, up to whole pixels      | 7 x 12                                                      | 9 x 12.67, both together        | 10.67 x 10.33                          |
| Line, with round ends          | 1.92                                                        | 1.36                            | 1.72                                   |
| Middle of the line, each arrow | 5 x 10, legs at 45°                                         | 7.33 x 3.54, legs at 44°        | Legs of 5.3 at 52° and 10.2 at 57.5°   |
| Between the two                |                                                             | 2.89                            |                                        |
| Column                         | 14, the arrow 0.83 past its middle                          | 12.33, the arrows in its middle | 15, the mark 6g - 1.83 past its middle |
| Before the column              | 8                                                           | 4                               | 16                                     |
| After it                       | The margin of the row: 16, or 20 in a window wider than 402 | The same                        | 12                                     |
| Color                          | tertiaryLabel: 60 60 67 @0.3, in dark 235 235 245 @0.3      | That of the value               | That of the words                      |

The arrow of a row looks the other way from right to left. It stays as it is where the row is switched off or held, in a sheet too.

### A scroll bar

All values were read from iOS 26.6.2 ([issue 143](https://github.com/anastaci1a/localica/issues/143), [issue 165](https://github.com/anastaci1a/localica/issues/165)), but for one that is our own. V is the height of the whole view, P that of the page with what lies under the bars.

| What            | Value                                                                                                                                                                                                       |
| --------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Its way         | T long: from 3 below the upper bar or the round corner there, whichever is lower, to 3 above the lower one                                                                                                  |
| Thumb           | A capsule 3 wide and T · V / P long, but at least 36, and 3 from the side                                                                                                                                   |
| Color           | Black @0.35 in light, white @0.5 in dark, also while it is held                                                                                                                                             |
| It comes        | At once                                                                                                                                                                                                     |
| It goes         | 1 s after the page rests, in 0.25 s, slow at both ends                                                                                                                                                      |
| A finger has it | After a rest of 0.1 s                                                                                                                                                                                       |
| Held            | 8 wide, the 5 more inward. It grows on a spring of stiffness 2131.4, and back on 947.3, both without a swing                                                                                                |
| The page        | Goes P / T times as far as the finger                                                                                                                                                                       |
| At the lift     | It flies on at 0.66 P / V times the speed of the finger, of which at most 3 dp a millisecond count. Below 0.25 it stops. That speed is 0.2 of the one between the last two moves, and 0.8 of the one before |
| Past an end     | Shorter by the way of the page, but at least 7 ([reading](#past-the-end))                                                                                                                                   |
| Its flight      | Keeps 0.998 of its speed each millisecond, and ends at 10 dp a second                                                                                                                                       |
| At the end      | The speed that is left, at most 3 dp a millisecond, takes it [past the end](#past-the-end)                                                                                                                  |
| Touch area      | 48 wide, and up to 20 above and below the thumb. The width is our own choice: iOS takes a finger up to 20 beside the bar                                                                                    |

It differs from iOS in these:

- P is [an estimate](ui_renderer.md#purpose), because only the heights in view are known, and the place is counted in elements. Where rows differ in height, both can be off.
- The thumb goes with the finger from the first pixel, so it stays where it was taken. In iOS the first 10 points do not count.
- For the same reason it does not lag at the least length. In iOS it does a little.
- The thumb can be taken as long as it is seen. In iOS it cannot while it fades.
- After 40 ms without a move a finger rests, and its page stays. iOS would count the old speed, if it hears nothing of a rest.

These are still missing ([issue 143](https://github.com/anastaci1a/localica/issues/143)):

- iOS clicks when the finger has the thumb.
- After a drag of the page iOS waits 0.25 s instead of 0.1 s.
- In iOS only a finger brings the bar. Here a scroll by Back does too.
- A finger on the thumb stops the page at its end. In iOS it takes it past that.
- In iOS a menu that scrolls shows its bar for a moment once it is open.

Not read in iOS: whether a finger can take the thumb of a menu, which corner of the screen a page counts, and the bar of a dialog and of a notice.

### Past the end

A page [follows the finger past its end](ui_renderer.md#past-the-end) and comes back. All values were read from iOS 26.6.2 ([issue 141](https://github.com/anastaci1a/localica/issues/141)). t is in ms, v in dp a ms.

| What              | Value                                                                                           |
| ----------------- | ----------------------------------------------------------------------------------------------- |
| With a finger     | 0.55 w / (1 + 0.55 w / D) past the end, after a way of w, where D is the height of what scrolls |
| Back from x, at v | e^(−0.01005 t) · (x + 499 (1 − 0.998^t) v), also after a fling into the end, from x = 0         |
| It is there       | Nearer than 0.5 and slower than 10 a second                                                     |

These are not as in iOS, or not known:

- The speed at a lift, and the way of a fling before the end, are Android's.
- A menu that scrolls stays where a finger pulls it. In iOS the whole menu gives.
- What the bar, its buttons and floating glass do was not read. Here they stay.
- Whether a page that fits shows its scroll bar was not read. Here it does not.
- That a caught page comes back from rest, and that the thumb keeps 7, was read but not run.
- A fling may take a low list further than a finger can. A finger that catches it there brings it nearer.

### A blur by pixel

`Blur.kt` blurs a part of a picture, each pixel by a radius of its own: the largest one times a mask. It knows neither page nor bar, and the [edge of the page](glass_buttons.md#the-edge-of-the-page) uses it.

It draws the picture into a layer, copies its pixels at half size, runs one program over the copy across and then down, and lays the result over the picture. A pixel without a radius stays empty, so the picture is seen there as it was. The others cover the sharp ones, so the picture must be opaque.

The copy is not drawn anew at half size. Android would then move each line of words to a whole pixel of the copy, so up to one of the picture beside its place, and the words would break where the blur ends.

The program takes every pixel of the copy up to 3 times the radius away, by the weights of a Gaussian. So a radius of 1 at a density of 2.8 is 9 of them in each pass. It reads two at once, at the point between them where Android mixes them by their weights.

The result is kept as pixels too. Android runs a program anew for each clip its layer is drawn in, so for each glass above. As pixels it can also be laid in several places, each in a clip of its own, for no other pass.

### One blur for small glass

What a blur costs on a phone is less its pixels than each change of the picture that is drawn into. A copy that Android blurs for itself takes five, or seven if the blur is wide.

So the copies of all small glass over one page lie beside each other in one picture, which `Copies.kt` blurs as a whole. That takes four, and two more for each piece.

Before each frame Android walks through the page once for each way that leads to it. So the picture shows it only once, at half its size and as far as the pieces see it, and each part is blurred out of that. If each part showed the page itself, seven pieces would cost 49 walks. [`CopiesTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/CopiesTest.kt) counts them.

Words at half size move to whole pixels of that, so a page looks different from an odd pixel than from an even one. So what glass shows begins an even number of pixels from the corner of its page, if need be one further out. All pieces over a page then share one picture, wherever they lie.

Each part keeps its own width, which grows with the glass and as it forms. Six rows above the part tell the program its columns, its last row, the width and where it begins in the page, as colors of 16 bits. It reads them as whole numbers, like the [distance in a flight](glass_flight.md#the-outline).

So the number of pieces is not fixed. Beyond its edge the last pixel of a part goes on.

A piece records the picture anew when it is drawn itself. It takes the first free place that is wide enough and keeps it, so no other part moves. A page that changes below still glass changes the picture without the glass. Glass over another page, such as a sheet, is in the picture of that.

The blur is a Gaussian. Android's own is the same up to a width of 4 pixels of the copy. Above, it blurs a still smaller copy, which is up to 14 of 255 off at the edge of a letter. Ours is up to 1, to which `CopiesTest` holds it.

Glass above M = 80, and glass that flies, keeps a copy of its own and Android's blur. It mostly lies alone over its page, and so many pixels that each read so many would cost more than the changes do.

### A further page

The values are read from iOS 26 and 27, which agree. A width is that of the page.

| What                     | Value                                                                                                         |
| ------------------------ | ------------------------------------------------------------------------------------------------------------- |
| The new page             | Comes from its whole width beside its place                                                                   |
| The covered page         | Goes 0.3 of its width the other way, and is cut where the new one lies                                        |
| Veil on the covered page | Black, up to 0.1                                                                                              |
| Shadow of the new page   | Black at 0.04, its outline 3 further up under a Gaussian 12 wide, the same all the way, and gone at rest      |
| Corners of both          | Those of the screen, from Android 12 on, and else none                                                        |
| Movement                 | That of a [switch that crosses](glass_controls.md#under-a-finger), but it ends 0.001 of the way from its goal |

The shadow is a picture that is made once for a slide, 34 wide beside the page, and goes through the scatter. It lies only outside the page, for a page in a sheet has no ground and would show it. `PassingTest` holds it to the Gaussian.

The title goes with its page. The buttons [stay in front of the pages](ui_renderer.md#further-pages), where they [form and dissolve](glass_buttons.md#how-they-come-and-go).

### Another tab

All of a tab [fades as one picture](ui_renderer.md#from-tab-to-tab), with its glass at full strength. That is 2.22.21 and 2.22.22 of the model, and the values are those of its table "A change of tabs" for a phone:

| What                 | From → to  | Starts at | Lasts   |
| -------------------- | ---------- | --------- | ------- |
| The new tab, opacity | 0 → 1      | 0.05 s    | 0.133 s |
| The new tab, scale   | 0.9933 → 1 | 0.067 s   | 0.4 s   |
| The old tab, opacity | 1 → 0      | 0.183 s   | 0.133 s |
| The old tab, scale   | 1 → 0.9933 | 0         | 0.2 s   |

Each is a spring without a bounce, and what it lasts is its response. It has gone 98.6% of its way by then. All is over at 0.467 s.

### Where the values come from

Two sources, and the second wins where they differ. "Model" is a row of the [model of the glass](https://github.com/anastaci1a/liquid-glass). "Reading" is what was read from iOS 26 (23G90) after it. A length there is taken as a dp here.

"From 48 to 160" means that the value goes evenly from one to the other while M does, and stays there beyond.

| What           | Value                                                                                                                                                                                                                                                  | Source                                                              |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------- |
| Blur           | One Gaussian at half size, [as wide](#how-wide-the-blur-is) as iOS makes a radius of 4/3 to 4, for M from 48 to 160                                                                                                                                    | Model: 2.1.2                                                        |
| Inner bend     | 0.25 M high but at most 20, 0.8 M far but at most 60                                                                                                                                                                                                   | Model: 2.1.3                                                        |
| Outer bend     | 0.125 M high, 0.2 M far, a share of 0.3 in the outermost point only                                                                                                                                                                                    | Model: 2.1.4, the share: reading                                    |
| Face, fill     | By the [look](#clear-and-tinted). Multiplied into one line per tone, the same at every size, and then times 0.97                                                                                                                                       | Model: 2.1.5 to 2.1.7, 2.1.13a                                      |
| Corners        | Soft on glass: each begins 1.53 times its radius along a side, or goes over to a part of a circle where there is no room for that. Solid surfaces have them too from Android 13 on. All else has parts of a circle, but for the mark of the chosen tab | Model: 2.21.1 to 2.21.6, 2.21.10                                    |
| Edge light     | A line 1 wide that falls to 0.3, its colors, and two lights across from each other                                                                                                                                                                     | Reading, instead of 2.1.11                                          |
| Its spread     | 90° to each side, and 160° for M from 166 to 201.3                                                                                                                                                                                                     | Reading                                                             |
| Shadow         | 8 down, 48 around, at every size                                                                                                                                                                                                                       | Model: 2.1.8, S1b                                                   |
| Its strength   | 0.2 to 0.36, times 0.5 to 0.25, both for M from 48 to 160, and none in dark                                                                                                                                                                            | Model: 2.1.9, 2.1.13a                                               |
| Scatter        | At most 0.43 of a level to either side, in a pattern of 0.753 across and 0.433 down, and for how much it covers the other way round                                                                                                                    | Own trial: the most that leaves a level as it is, in half precision |
| Solid          | 0.9506 in light and 0.0776 in dark: 0.98 and 0.08, times 0.97                                                                                                                                                                                          | Model: 2.1.21a, 2.1.13a                                             |
| Solid and flat | 215, in dark 15: what the face and the fill of [glass on glass](#glass-on-glass) make of 242 and 20                                                                                                                                                    | Model: 2.4.7a                                                       |
| Solid, shadow  | That of glass. On Android 9 to 12 a Gaussian of 17 instead, at most 0.4% off on straight sides                                                                                                                                                         | Model: 2.1.8, the 17: fitted to it                                  |

Each look has a face of its own. Where there are two values, the second is for dark, here and below.

| Look   | Black becomes | White becomes | Colors            | Fill                          | Source                        |
| ------ | ------------- | ------------- | ----------------- | ----------------------------- | ----------------------------- |
| Clear  | 0.5 or 0.2    | 1.03 or 0.6   | As they are       | White or black at 0.4         | Model: 2.1.5, 2.1.6           |
| Tinted | 0.25 or 0.2   | 1.03 or 0.75  | 2 times as strong | White at 0.8, or black at 0.6 | Model: 2.1.7, and the reading |

[Glass on glass](#glass-on-glass) has these instead, and all else is as above. The reading is that of [issue 174](https://github.com/anastaci1a/localica/issues/174).

| What                            | Value                                                                                  | Source                    |
| ------------------------------- | -------------------------------------------------------------------------------------- | ------------------------- |
| Blur                            | [As wide](#how-wide-the-blur-is) as iOS makes a radius of 4 to 6, for M from 48 to 120 | Model: 2.4.7a             |
| Face                            | Black becomes 0.2 or 0.15, and white 0.95 or 0.6                                       | Model: 2.4.7a             |
| Fill                            | White at 0.1, or black at 0.4                                                          | Model: 2.4.7a             |
| Bends, edge light, shadow, 0.97 | None                                                                                   | Model: 2.4.7a, reading    |
| Tint                            | At its full opacity, by the [same law](glass_buttons.md#the-values)                    | Reading, instead of 2.4.7 |

### How wide the blur is

iOS copies the page at a quarter of its size. There its radius is r = radius · density · 0.25 · 1.6 pixels.

It halves the copy again and again, blurs each half, and mixes two of them. The level log2(r), or log2(1 + r/2) for r below 2, tells which: 2.3 is the second with 0.3 of the third.

The half n has a Gaussian with the square 1.336 · (4ⁿ − 1) + 4ⁿ/6. The skin draws one Gaussian with the mixed square, 4 times as wide for the whole page. So the width in dp differs by density:

| Radius | At 2 | At 2.625 | At 3 |
| ------ | ---- | -------- | ---- |
| 4/3    | 3.43 | 2.9      | 2.66 |
| 4      | 8.22 | 8.03     | 8.61 |

The source is a reading of iOS 26 (23G90). [`FormingTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FormingTest.kt) holds the skin to the table.

The tab bar has these of its own, all from the reading:

| What               | Value                                                                                                                                             |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Height, corners    | 62, a pill                                                                                                                                        |
| Margin             | At least 21 at the sides and the bottom, in the middle: 52 less half the height                                                                   |
| Width              | As its tabs need. The whole room between the margins from 4 tabs on, or with a list that floats on every tab. Nothing else that floats changes it |
| A tab              | 54 high, 4 from the edge, w + 40 wide for the widest label w, at least 54, and 8 over the next                                                    |
| One of n that fill | (r + e(n − 2)) / n wide, at least 54 + 2e, evenly over the room r inside the 4. e is 20, or 11 from 5 on. A single one has all of r               |
| The same, tight    | (r − 20) / n + 20 wide, at most 74, if r − 2e − 54n is less than 14(n − 1). In iOS 27 it is not held to 74                                        |
| Chosen tab         | A color matrix per tone, met on gray by blending                                                                                                  |

### The colors

Each is a system color of iOS 26 and 27, in sRGB from 0 to 255, with its alpha after the @. One with an alpha lets through what lies below it.

| What                                         | System color        | Light             | Dark              |
| -------------------------------------------- | ------------------- | ----------------- | ----------------- |
| Page                                         | systemBackground    | 255 255 255       | 0 0 0             |
| `text`                                       | label               | 0 0 0             | 255 255 255       |
| `quiet`                                      | secondaryLabel      | 60 60 67 @0.6     | 235 235 245 @0.6  |
| `disabled`, a switch off, the arrow of a row | tertiaryLabel       | 60 60 67 @0.3     | 235 235 245 @0.3  |
| `accent`                                     | systemBlue          | 0 136 255         | 0 145 255         |
| `onAccent`                                   | white               | 255 255 255       | 255 255 255       |
| `fill`                                       | secondarySystemFill | 120 120 128 @0.16 | 120 120 128 @0.32 |
| A button on a page, switched off             | tertiarySystemFill  | 118 118 128 @0.12 | 118 118 128 @0.24 |
| A switch on                                  | systemGreen         | 52 199 89         | 48 209 88         |
| `destructive`                                | systemRed           | 255 56 60         | 255 66 69         |

### The text styles

Each style is the one iOS 26 (23G90) uses for the same words, at its default text size. Size and line height are in sp, so all words but those of a tab grow with the text size. The spacing is in em, and makes a line of Inter as long as Apple's. All values are from the reading.

| Style        | Size, line height | Weight | Spacing | On iOS                                            |
| ------------ | ----------------- | ------ | ------- | ------------------------------------------------- |
| `largeTitle` | 34, 41            | 700    | 0.0019  | The large title of a page                         |
| `title`      | 17, 22            | 600    | −0.0109 | The title in a bar or an alert                    |
| `heading`    | 17, 22            | 600    | −0.0109 | The header of a section                           |
| `body`       | 17, 22            | 400    | −0.0207 | The title of a row                                |
| `label`      | 17, 22            | 500    | −0.0158 | A button in a bar or in an alert                  |
| `caption`    | 15, 20            | 400    | −0.0156 | The second line of a row, the message of an alert |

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

A style has the font in its own weight, and in 700 for the phone's bold text. One on its way between two has it in the weight of the moment, so that strokes grow. That is our own choice: iOS fades from one text to the other.

Neither Android nor Compose sets the optical size, so each style sets it to its own size, times the text size of the phone.

### What is open

Each of these has the plainest value until it is known:

- That the light has no limit before the mix was read, not seen on a screen (G87). A light that still fades is cut at white below the next.
- A group of buttons at the bottom answers as one in the bar at the top (G36), and a notice as a banner (G38).
- A new press goes on from the place and speed of the last one (G40).
- Glass does not stretch when it is itself moved (2.11.6, G41).
- iOS stops a scale of a menu 0.001 from its goal. Here it swings on, and is up to about 0.001 off.
- In iOS 27 the pulse of a menu turns with the edge it keeps, not with the half of the window.
- How wide iOS blurs was read for a lens, and is taken to hold for all glass (G15).
- One Gaussian for the two copies of iOS is up to 2 of 255 off. Glass on glass was not reckoned.
- Above M = 64, glass on iOS also takes color from far around it (2.1.10). It is left out: its second, much wider blur is not known.
- Apple says that large glass is more opaque. No value for that is known (G4).
- How flat glass changes its look when a menu grows out of it is not known. Here no button on a sheet has a menu.
- How glass on a screen of iOS goes from one look to the other is not known. Ours changes at once.
- In the look Tinted, iOS may give the edge of a page the tone of the page. Ours has that of what scrolls there, in both looks.
- How iOS goes over to Reduce Transparency and back was not read. Ours does so in one frame.
- With Reduce Transparency a grown sheet may be 255 in iOS, in dark 28 28 30, as without (2.17.9). Ours keeps the color of a low one.
- With Reduce Transparency the shadow is as strong as without. That follows from the model (2.0.3d, 2.2.16b, 2.3.16) and was not read on a screen.
- That a button on a low sheet is flat was read without Reduce Transparency (1.4.11). Its numbers with it are known (2.4.7a).
- With sections such a sheet is 242 242 247, in dark 28 28 30, at every height. For a low one that was not read.
- How strong the colors are in glass of the look Tinted that is half formed was not read. It follows from the law of the face.
- Flat glass does not follow the settings of iOS for more contrast or less motion, and neither does other glass.
- The variant is taken as regular (G16), and no corner turns the bend (2.21.8, G104).
- The app asks for no headroom, so all colors end at white (G12, G18, G87), and glass has the values for that (2.1.13a).
- The 0.97 also holds in the outer 2 pixels, where iOS lets it fade out. That is at most 8 of 255, mostly below the edge light.
- The mark has no 0.97 as a lens, and in dark only a lens has a shadow (G15).
- The limit is there for the [gray of a menu](glass_presses.md#what-is-open).
- It costs a gray up to 17 of 255 in a menu, 12 on other large glass and 3 on a bar. Strong colors lose more.
- Only glass in a [bar](glass_buttons.md#veil-or-shade) follows what lies below it. All other glass keeps the tone of the phone (G3).
- A label beside the arrow of a menu ends 46 from the edge, where Apple's goes on to 40. So a long one can break a word earlier.
- An item of a menu with a line of small text is 61 high, where Apple's is 60.
- Apple ends a label in a menu after three lines, and makes a menu wider at the largest text sizes. Ours does neither.
- How iOS goes on if another tab is chosen on the way is not known. Ours turns the same way round.
- What iOS shows in the narrow rim around two smaller tabs is not known. Ours shows the window behind the app.
- The covered page is cut along the round corners of the new one. In iOS the cut is a straight line.
- The icons, in one weight, and the mark of the Back button are those of the plain skin.
- The arrow of a submenu is that of a row, 7 x 12. Apple's is drawn for text of 15 there, and is 6.33 x 10.67.
- The long leg of the check mark is 10.2, and Apple's was read as 10.3. The mark is as wide and as high as Apple's.
- Whether Apple's check mark looks the other way from right to left was not read. Ours does not.
- Icons in a menu, and the column they stand in, do not grow with the text. Whether Apple's do was not read.
- Where Apple's arrow of a submenu lies beside larger letters was not read.
- Apple may treat the color of an arrow on glass as it does that of words there. Ours lies flat on it, as our words do.
- Whether iOS shows an arrow in a row that floats was not read. Ours does if the row leads on.
- Items that scroll below the title of a submenu show between its words. Apple marks its title for an effect there, whose look was not read.
- The title of a submenu is semibold with its arrow down from the first frame. Apple's fades from the words of the item, and its arrow turns.
- A submenu whose item has scrolled away goes to where that was. Apple's fades and shrinks to 0.2.
- How high an item of Apple's is with smaller letters was not read.
- When a fling takes the items of a submenu past their start, its title stays. Apple's was only read while they lay scrolled.
- At the sizes of text for accessibility Apple's title of a submenu scrolls with the items. Ours stays.
- When a submenu and its menu close at once, its title fades like what a menu grows out of. How Apple's goes was not read.
- New items of an open menu are there at once. Apple's fade in on the spring of the size, while the old ones fade out.
- iOS moves and shrinks a lifted row that has no room beside its menu. Ours stays, and its menu scrolls in what room there is.
- A menu beside a row lies 2 off Apple's place, because Apple measures from its lifted row, which is 0.92 as large. Ours measures from the row.
- The menu of a choice near the middle of the window keeps to a side of its value. Apple centers it within 5% of the middle.
- Whether iOS puts a gray capsule behind the value on a plain page is not known. Ours has none.
- Beyond the edge of the window there is nothing to bend, so the last pixel goes on.
- Flat surfaces, solid ones before Android 13, and a gray up to the edge of glass have [round corners](#how-glass-is-drawn). In iOS they are soft (2.21.10).
- A picture has a [round corner](#how-glass-is-drawn) too, soft in iOS. At 8 the two are less than half a pixel apart.
- The tiles of Music's start page have a corner of 7, and a line that is tertiaryLabel in dark. All tiles here are as in the library.
- The tab bar goes smoothly from one width to the other, which is our own choice. In iOS it jumps.
- On the small player, Music's line is 0.5 wide and adds white @0.2 to the cover. Here it is that of a row.
- The small player keeps its height at every text size in iOS. On a phone on its side it is 44 high, and up to 64 on a tablet.
- A row holds no buttons, so the small player has none. Music's are 32 wide, 12 apart and 20 from the edge.
- The spacing of its first line is that of the second, not one that was read for a weight of 500.
- The width of a label is that of its words here, not of Apple's button.
- The bottom margin counts the phone's own bar as Apple's home allowance.
- From about 1.3 times the text size on, the large title is higher than its room and reaches up beside the buttons.
- Apple's tab is 10 and medium below an icon, and its button on a page is regular, at 17 or 15. Both have `label` here.
- A value in a row is 15, but for that of a choice. Apple's is always 17.
- A picture is 8 from the words of its row, and a subtitle has no room above it. Apple's are 16 and 4, but for the small player.
- On glass, black at 0.06 takes a share of each color. iOS takes 0.06 off each (2.19.18), so ours is up to 5 of 255 lighter, over black.
- The line above a held row stays, and through the gray on glass the one below it shows. In iOS both go (2.19.1).
- A section that floats has no block of its own.
- The spacing was read for English, at the default text size.
- With the bold text of Android 12 and later, Compose adds 300 to the weight twice, so the words are at 900.
- Compose keeps a font while the app runs, so another text size of the phone changes the cut only after a new start.
- The mark of the chosen tab has no blur, and over strong colors it is up to 16 of 255 off.

## Usage

The skin is made from the values that the app keeps for it, and can be changed while the app runs:

```kotlin
val offer = remember(kept) { glassSkin(kept) }
Renderer(screen(offer.options), offer.skin, pictures) { state = next(state, it) }
```

## Interface

| Name        | What it is                                                                                                                                                                           |
| ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `glassSkin` | The plain skin in Inter and in the colors of iOS, with glass for what floats or opens, in the look that was kept. It offers the switch for solid surfaces and the choice of the look |
| `GlassSkin` | The same skin as it is without any choice                                                                                                                                            |

## Dependencies

- [`ui_skin`](ui_skin.md), for the contract it fulfils.
- [`ui_spec`](ui_spec.md), for the role of a button, the choice of the look and the switch for solid surfaces.
- [`skin_android`](skin_android.md), for everything but the glass, the words and the colors.

## Outputs

An Android library. It hands on `ui_skin`, brings the font with its license, and draws only where a surface of glass is shown.
