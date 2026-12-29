# Glass buttons

How the buttons of the header and those that float over a page are put together, as a part of the [glass skin](skin_glass.md). A button that scrolls with its page is the plain skin's, and [a press](glass_presses.md) does to it what it does in iOS.

## The rule

Icons next to each other share one [glass](skin_glass.md#how-glass-is-drawn). Words have a glass of their own, and so has the primary action. That one alone has a tint: tones of the accent that follow the brightness of the glass without it.

A button with a glass of its own keeps it while it is switched off, but does not answer a finger (2.12.11).

The bar of the header has no surface, because glass shows only what lies behind the bar. In its place the page [goes out of sight](#the-edge-of-the-page) under the title and the buttons.

## The values

Where there are two values, the first is for the header and the second for what floats. The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass), or its table of measures or of words. A length there is taken as a dp here.

| What                           | Value                                                                 | Model                  |
| ------------------------------ | --------------------------------------------------------------------- | ---------------------- |
| Who shares                     | Icons without a tint                                                  | 2.13.1, 2.13.6, 2.13.7 |
| Height                         | 44 and 48, a capsule, and a circle around one icon                    | 2.12.7, 2.13.2         |
| Beside an icon                 | 10 and 12 alone, 11 and 13 among others                               | Measures               |
| Between two icons in one glass | 8 and 4 more, so 30 in all                                            | Measures               |
| Beside words                   | 16                                                                    | Measures               |
| Between two pieces             | 12                                                                    | Measures               |
| To the sides of the window     | 16 and 28                                                             | Our own, 2.13.11       |
| Words                          | `label`, and `heading` for the primary action                         | 2.13.4                 |
| Tint                           | The accent, by the law with two colors                                | 2.5.7a, 2.5.7b         |
| Words on the tint              | Black where the luma of the accent is above 195 of 255, else white    | Words                  |
| Tint, switched off             | A gray with the luma of the accent, at 0.45 in light and 0.35 in dark | 2.12.10                |
| Words, switched off            | (60, 60, 67) in light and (235, 235, 245) in dark, at 0.3             | Words                  |

## The edge of the page

At each bar a soft band of the page's color lies over the page, as wide as the window. It is the scroll edge effect of iOS. It is a part of the page, so the thumb of the scroll bar, the title and all glass lie over it, and glass shows it too (2.18.1, 2.18.21).

Both bars have one rule, and the band at the bottom is the one at the top turned round. The line is where the band has half its strength.

| What               | Value                                                                                        | Model                      |
| ------------------ | -------------------------------------------------------------------------------------------- | -------------------------- |
| Color              | That of the page, at 0.85                                                                    | 2.18.3                     |
| Edge               | A Gaussian of 18, from 54 inside the line to 54 outside, as a gradient with a stop at each 9 | 2.18.2                     |
| Line at the top    | 10 above the lower edge of the header                                                        | 2.18.12, 2.18.13           |
| Line at the bottom | The upper edge of the tab bar, whatever floats above it. Without a tab bar there is no band  | 2.18.10a, 2.18.12, 2.18.15 |
| It is there        | While the page goes on past the bar, so not at its very top or its very end                  | 2.18.17                    |
| It comes and goes  | On a spring of 0.35 s without a bounce, of 0.2 s under a finger. A new page has it at once   | 2.18.18                    |

The band is two rectangles in the drawing of the page, so it needs no pass and no layer.

## What is open

- How a tint's brightness is weighed (G45) and in which color space it is laid on (G8) are not known. Here both use the encoded color.
- Glass does not [measure](skin_glass.md#what-is-open) brightness yet (G3). So no shade takes the place of the page's color, and the title never turns white (2.18.4 to 2.18.8, 2.18.22 to 2.18.25).
- For the same reason the light under a finger is as strong in a bar as elsewhere. In iOS it follows the brightness below the bar (2.11.11, 2.18.22, G34).
- The band does not blur the page. In iOS it does, by 1 at most (2.18.9).
- The large title docks above the band. In iOS it goes out of sight under it, like a row (2.18.14).
- The band also springs when the page changes without a scroll. In iOS it is then there at once (2.18.18).
- The band at the top comes with the first pixel, not once the page has moved by 10 (2.18.13).
- Where the phone asks for solid surfaces, the band stays soft. In iOS it is then an even surface (2.18.10).
- The header ends 16 from the side of the window, as the page does, and goes on in lines 12 apart. Both are our own choice.
- What floats lies 12 above the tab bar, which is our own choice. The 28 of iOS (2.13.11) are for a toolbar without tabs below it.
- A glass that icons share also answers under one that is switched off. In iOS it does not (2.12.11).
- The gap between two icons in one glass takes no tap. In iOS each reaches to its middle (2.13.10).
- The words of the primary action dim under a finger. In iOS they do not.
- An icon with words shows the icon alone, and an icon is 24 high (G46), as in the plain skin.
- The words of what deletes are red, as in the plain skin. Apple names no color for them on glass (G50).
