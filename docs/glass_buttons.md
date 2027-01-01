# Glass buttons

How the title and the buttons of the header are put together, and the buttons that float over a page, as a part of the [glass skin](skin_glass.md). A button that scrolls with its page is flat, in the plain skin's shape, and [a press](glass_presses.md) does to it what it does in iOS.

## The rule

Icons next to each other share one [glass](skin_glass.md#how-glass-is-drawn). Words have a glass of their own, and so has the primary action. That one alone has a tint: tones of the accent that follow the brightness of the glass without it.

A button with a glass of its own keeps it while it is switched off, but does not answer a finger (2.12.11). On a sheet that is not grown it is [flat](skin_glass.md#glass-on-glass), with a tint or without.

The bar of the header has no surface, because glass shows only what lies behind the bar. In its place the page [goes out of sight](#the-edge-of-the-page) under the title and the buttons.

## The values

Where there are two values, the first is for the header and the second for what floats. The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass), or its table of measures or of words. A length there is taken as a dp here.

| What                           | Value                                                          | Model                  |
| ------------------------------ | -------------------------------------------------------------- | ---------------------- |
| Who shares                     | Icons without a tint                                           | 2.13.1, 2.13.6, 2.13.7 |
| Height                         | 44 and 48, a capsule, and a circle around one icon             | 2.12.7, 2.13.2         |
| Beside an icon                 | 10 and 12 alone, 11 and 13 among others                        | Measures               |
| Between two icons in one glass | 8 and 4 more, so 30 in all                                     | Measures               |
| Beside words                   | 16                                                             | Measures               |
| Between two pieces             | 12                                                             | Measures               |
| Takes a finger                 | In the box of its glass, and to the middle between two in one  | 2.13.10                |
| To the sides of the window     | 16, or 20 above a width of 402, and 28, or 21 above a tab bar  | 2.14.9e, 2.13.11       |
| To what is below               | 28 to the bottom of the window, 8 to a tab bar                 | 2.13.11, reading       |
| Words                          | `label`, and `heading` for the primary action                  | 2.13.4                 |
| Tint                           | The accent, by the law with two colors                         | 2.5.7a, 2.5.7b         |
| Words on the tint              | White, because the luma of the accent is below 195 of 255      | Words                  |
| Tint, switched off             | A gray of 0.531 at 0.45 in light, and of 0.556 at 0.35 in dark | 2.12.10                |
| Words, switched off            | [tertiaryLabel](skin_glass.md#the-colors)                      | Words                  |

## How they come and go

A button in the header, or one that floats, forms where it lies and dissolves there, as in iOS. No glass is faded. It bends the page first, and its color and its haze come later ([issue 162](https://github.com/anastaci1a/localica/issues/162)). Only what lies on it fades.

How far it has formed is p, from 0 to 1. A spring is given by its damping and its response in seconds. Where there are two, the second is for what floats.

That one bounces, so p goes 3 % beyond 1. Bends, blur, the fills of the face and the radius of the shadow follow it there, and no opacity does.

| What                      | At p                                                                                                                                                                                                      | Model                       |
| ------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------- |
| Both bends                | Their height and their way times p, and the share of the outer one too                                                                                                                                    | 2.6.12                      |
| Blur                      | Its radius times p, mixed over the sharp page by p                                                                                                                                                        | 2.6.12                      |
| Face                      | It keeps 1 − 0.4p² of the page and in light adds 0.4p² of white. What it does by brightness goes with p² · (1 − 0.4p). The look [Tinted](skin_glass.md#clear-and-tinted) has its own fill in place of 0.4 | Issue 162                   |
| Its factor of 0.97        | From 1                                                                                                                                                                                                    | Our own start               |
| Tint                      | Its opacity times p²                                                                                                                                                                                      | Issue 162                   |
| Edge light                | Its opacity times p                                                                                                                                                                                       | 2.6.12                      |
| Shadow                    | 48p around, and its opacity times p²                                                                                                                                                                      | 2.6.12                      |
| Words, icon               | Their opacity is p, then a blur of 10 · (1 − p)                                                                                                                                                           | 2.6.3, 2.6.4a               |
| Size                      | What floats comes 1.2 times as large, but no side by more than 16, and shrinks to 1 on its spring. It goes as large as it is                                                                              | 2.6.3, 2.6.4, 2.13.14f      |
| It comes                  | On 1 and 0.416, after 0.04 s, and on 0.75 and 0.416, at once                                                                                                                                              | 2.13.14, 2.13.14a, 2.13.14f |
| It goes                   | On the same springs, at once                                                                                                                                                                              | 2.13.14, 2.13.14a, 2.13.14f |
| It turns round on the way | From its place and speed, without a wait                                                                                                                                                                  | 2.6.5a                      |

While p is not 1, there is one more pass, the sharp page as a second row below the glass, and what lies on the glass is blurred. At 0 nothing is drawn. Glass that stands runs the same program, as a phone needs long to translate a second one.

### How the words are blurred

What lies on the glass is drawn once, and then again at half the size of the last until the widest blur is at most 4 pixels in it. That is three times at a density of 2.5. These pictures are kept until the glass stands.

A frame takes the largest one in which its own blur is at most 4 pixels, blurs it and draws it enlarged. That is two passes at every p, one across and one down, and the wider the blur, the smaller they are.

Up to 4 pixels Android blurs a picture as it is. For a wider blur it makes such halves itself, but anew in every frame, because the radius is another one. With them and with bringing the result back to its full size that was up to six passes.

To halve and to enlarge blurs a little too, by a variance of a quarter of a pixel of the smaller picture. The blur has that much less, so all together is the Gaussian of the table.

At p = 0.1, 0.5 and 0.9 no pixel of a word is more than 2 of 255 from the blur that Android works out at full size. [`WordsTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/WordsTest.kt) holds that on a computer, so not on a GPU.

## The title

A page has a large title in its own room, which scrolls away with it like a row. Once nothing of that room is left, a small one comes in the bar. The change takes its own time, not the finger's, and turns round from where it is.

| What                | Value                                                                                                                 | Model            |
| ------------------- | --------------------------------------------------------------------------------------------------------------------- | ---------------- |
| Large title         | As far from the side as the page, its letters 16 above the end of the room, which lies right below the buttons        | 2.14.9, 2.14.9h  |
| Pulled past the top | It is larger by the share of the way in 0.66 of the window's height, at most 1.1 times, and never wider than its room | 2.14.12          |
| Small title         | In the middle of the bar, or at the start of its room if it would come too near the buttons on either side            | 2.14.9a, 2.14.9c |
| Its room            | From the margin of the page, or 12 after Back or the X, to 12 before the first button                                 | 2.14.9b          |
| Too long            | One line, which ends in "…"                                                                                           | 2.14.9g, G88     |
| Gone                | With a room of less than 75                                                                                           | 2.14.9f          |
| They change places  | When all of the large title's room has passed                                                                         | 2.14.10          |
| The large one       | Fades in 0.2 s                                                                                                        | 2.14.11          |
| The small one       | Comes from 15 lower, out of a blur of 4 and a fade, and goes the same way                                             | 2.14.11          |
| Its spring          | 0.45 s to come and 0.7 s to go, without a bounce                                                                      | 2.14.11, G88     |
| Moved by code       | The right one is there at once                                                                                        | 2.14.11          |

## The edge of the page

At each bar a soft band lies over the page, as wide as the window. It is the scroll edge effect of iOS. It is a part of the page, so the thumb of the scroll bar, the title and all glass lie over it, and glass shows it too (2.18.1, 2.18.21).

The band is a veil in the page's color, or a shade in black where the page below the bar is of the other kind: dark in a light app, or bright in a dark one. The title and the glass of the bar turn with it. See [which of the two](#veil-or-shade).

Both bars have one rule, and the band at the bottom is the one at the top turned round. The line is where the band has half its strength.

| What               | Value                                                                                                                   | Model                      |
| ------------------ | ----------------------------------------------------------------------------------------------------------------------- | -------------------------- |
| Color              | The page's at 0.85, or black                                                                                            | 2.18.3                     |
| Edge               | A Gaussian of 18, from 54 inside the line to 54 outside, as a gradient with a stop at each 9                            | 2.18.2                     |
| Blur               | Of the page, by 1.25 of the band's strength less 0.25, so by 1 at most, below the color                                 | 2.18.9                     |
| Line at the top    | 10 above the lower edge of the header                                                                                   | 2.18.12, 2.18.13           |
| Line at the bottom | The upper edge of the tab bar, whatever floats above it. Without a tab bar there is no band                             | 2.18.10a, 2.18.12, 2.18.15 |
| It is there        | While the page goes on past the bar, so not at its very top or its very end                                             | 2.18.17                    |
| It comes and goes  | On a spring of 0.35 s without a bounce, of 0.2 s under a finger. A new page has it at once                              | 2.18.18                    |
| Fast scrolling     | Takes the blur alone: all of it is there up to 0.3 in a ms and none from 0.6 on, in 16 steps, by the spring of the band | 2.18.19                    |

The color is two rectangles in the drawing of the page. The page is recorded in a layer of its own below them, so that it can be blurred, and measured without them.

In [a sheet](glass_alert.md#a-sheet) the color is that of the glass, so it is taken out of the content instead. The [bar](glass_alert.md#its-bar) there is its header.

The blur is [one of the skin](skin_glass.md#a-blur-by-pixel), and the page goes softer pixel by pixel toward the bar. It begins 16 outside the line. With solid surfaces, so also before Android 13, there is none (2.18.10).

What is drawn again goes to 18 outside the line. Android draws the end of a gradient a little late, and a copy that ends before it would show its last row twice.

Both bars share one blur. The strip at the bottom is drawn right below the one at the top, blurred with it, and laid back in its place. Neither reads the other, because both end without a radius. So two bars cost as many passes as one, and a page that is fast, or has no band, costs none.

Without a lower bar, as on a sheet, there is no lower strip.

The speed is that of the finger, or of the page once it flies on. That of a finger is a fifth of its last way and four fifths of the one before, each in its own time.

A scroll by code has none. A finger that stops leaves the blur as it is, because only a page that moves changes it, as in iOS. One that leads a whole sheet has no speed either.

### Veil or shade

Here l is the brightness of the page below one bar, and L that of the page's color. Both are encoded, from 0 to 1. Each bar has its own.

| What                  | In a light app                                                                               | In a dark app                              | Model            |
| --------------------- | -------------------------------------------------------------------------------------------- | ------------------------------------------ | ---------------- |
| The veil comes        | Above l = 0.9 L                                                                              | Below L + 0.1 (1 − L)                      | 2.18.5, 2.18.6   |
| The shade comes       | Below l = 0.7 L                                                                              | Above L + 0.3 (1 − L)                      | 2.18.5, 2.18.6   |
| The shade             | Black at 0.25                                                                                | Black at 0.6, or at 0.3 below light glass  | 2.18.4 to 2.18.6 |
| Title                 | Dark on the veil, white on the shade                                                         | White                                      | 2.18.24          |
| Status bar            | As the title, from the middle of its way on                                                  | White                                      | 2.18.27, 2.18.28 |
| The glass turns dark  | Below l = 0.2                                                                                | Below 0.6                                  | 2.1.23, 2.18.23  |
| The glass turns light | Above l = 0.5                                                                                | Above 0.9                                  | 2.1.23, 2.18.23  |
| Light under a finger  | Level 0.9 to 0.25 by the 1.25th power of l, of the shaded l and 0.75 at least on light glass | The same, and of 0.4 at most on dark glass | 2.11.11, 2.18.22 |

Between two limits all stays as it is, so nothing flickers. The rest is the same in both:

| What              | Value                                                                                                                                          | Model           |
| ----------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- | --------------- |
| Speed             | The veil comes back only below 0.15 in a ms, by the speed that takes the blur                                                                  | 2.18.7          |
| Lag               | A new l counts 0.7 and the one before 0.3, which at first is 1 in a light app and 0 in a dark one. 0.35 s after the last frame it counts alone | 2.18.8          |
| Way               | A spring of 0.6 s without a bounce, also at the first measure                                                                                  | 2.18.8, 2.18.23 |
| At first          | The veil, as in iOS. The tone of the phone in the glass is our own choice                                                                      | G85             |
| Where l is taken  | The mean of the bar's whole height and the window's width, ten times a second. Our own choice                                                  | G85             |
| How it is weighed | By luma, on the encoded color. Our own choice                                                                                                  | G45             |

The look belongs to the page. While another page covers it, nothing is measured and nothing turns. It comes back with the look that it was turning to, already settled, in its first frame. What changed meanwhile turns it on the spring. A change of tab forgets the look, so a tab begins with the veil each time.

### How the page is measured

The recorded page is drawn once more into a picture of 64 by 16 pixels for each bar. The GPU does that, and another thread takes the mean. The answer comes a frame or two later.

The page is handed over as a frame begins, before anything in it changes. Handing it over waits until the GPU's thread is done with the frame before. The new frame waits for that anyway, so it is later only by the measure itself. Between two frames the same wait would make all that moves jump.

A touch may already have changed something by then. The next frame measures instead.

Two pages on their way are measured one after the other. So the record of a page is kept from its first drawing until it is gone, whatever changes meanwhile.

If no picture comes within a second, the bars turn to the veil, and the next measure tries again.

Only a frame leads to a measure, so a page at rest costs nothing. A late picture, another page and an animation all draw frames. A bar without a band is never measured.

It relies on Android, and only a phone can show it. What is posted for a time that is over comes before the frame of Compose. The window is dirty once something in it has changed. An `ImageReader` tells when it has the picture.

Android takes the surface of the measure away in the background, so each measure sets it anew. With solid surfaces, so also before Android 13, there is always the veil.

## What is open

- While pages slide, a measure can be left out, because the window may already count as changed. iOS measures then too.
- A tab that goes keeps its look until it is out of view. In iOS it turns back to the veil under the new one.
- How a tint's brightness is weighed for its words (G45) and in which color space it is laid on (G8) are not known. Here both use the encoded color.
- The gray of a tint that is switched off is weighed in linear light, by our own choice of weights (G45).
- The shade of iOS covers less than its veil. By calculation a white title on it falls below 2 to 1 over a bright gap between dark pictures.
- For the same reason a white title in dark is harder to read over white than it was on the veil.
- The words of the chosen tab have the accent, in the tone of the glass. How iOS fits them to the glass is not known (G54).
- The status bar has only two looks in Android, and goes from one to the other in 0.12 s. The title takes the 0.6 s of its spring.
- The status bar has no limits and no measure of its own, as iOS has for a page without a header, because every page has one (2.18.29).
- The colors of the glass follow its tone, but not l itself, and the shade does not darken them (2.1.16 to 2.1.19, 2.18.25).
- The brightness is not rounded to 32 steps as in iOS, which is 0.03 at most (2.1.23).
- The shade of 0.1 for a dark app without a title or a button is left out, because the header always has a title (2.18.6).
- In a light app the shade is never 0.6, as it is in iOS for an effect that prefers dark (2.18.5).
- iOS has no large title in a window of compact height, and here there is one (2.14.9i).
- The title comes as fast after a slow scroll as after a quick one. In iOS a quick one shortens the spring and lets it bounce (2.14.11).
- From which point the large title grows is not known (2.14.12). Here it keeps its start and its lower edge.
- The room of the large title is as high as the bar, so 54 where iOS has 52 (2.14.9). That is our own choice.
- A page moved by the thumb of its scroll bar counts as moved by code until it flies on, which is our own choice.
- While the small title has no room, a scrolled page shows no title.
- The band also springs when the page changes without a scroll. In iOS it is then there at once (2.18.18).
- The band at the top comes with the first pixel, not once the page has moved by 10 (2.18.13).
- With solid surfaces the band stays soft. In iOS it is then an even surface (2.18.10).
- The page keeps 20 above a width of 402 also with a safe area at both sides. In iOS it then keeps 16.
- A button that stays changes its size or place at once. What iOS does is open (G49), but with Prefer Cross-Fade it goes out and comes back (2.13.14b).
- That the glass takes the size as well as its words is inferred (G78).
- Around p = 0.7 words are 3 and icons 5 of 255 from Android's blur at full size. By calculation that is less near the Gaussian on a GPU.
- A button that turns round to come again is not larger anew, which is our own choice (2.6.5a).
- With solid surfaces, or before Android 13, the surface of a button [fades](ui_skin.md#purpose) instead.
- The header goes on in lines 12 apart, which is our own choice.
- What floats above a tab bar has the sides of the bar, as in iOS 26. In iOS 27 it is 28 from the sides.
- A glass that icons share also answers under one that is switched off. In iOS it does not (2.12.11).
- A button lets go of a finger 5 or less outside its glass. In iOS that is 15 ([issue 185](https://github.com/anastaci1a/localica/issues/185)).
- The words of the primary action dim under a finger. In iOS they do not.
- An icon with words shows the icon alone, and an icon is 24 high (G46), as in the plain skin.
- The words of what deletes are systemRed, as in a menu. Apple names no color for them on glass (G50).
