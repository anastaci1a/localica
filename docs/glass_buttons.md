# Glass buttons

How buttons that float over a page are put together, as a part of the [glass skin](skin_glass.md). A button that scrolls with its page is the plain skin's.

## The rule

Icons next to each other share one [glass](skin_glass.md#how-glass-is-drawn). Words have a glass of their own, and so has the primary action. That one alone has a tint: tones of the accent that follow the brightness of the glass without it.

A button with a glass of its own keeps it while it is switched off, but does not answer a finger (2.12.11).

## The values

The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass), or its table of measures or of words. A length there is taken as a dp here.

| What                           | Value                                                                 | Model                  |
| ------------------------------ | --------------------------------------------------------------------- | ---------------------- |
| Who shares                     | Icons without a tint                                                  | 2.13.1, 2.13.6, 2.13.7 |
| Height                         | 48, a capsule, and a circle around one icon                           | 2.12.7, 2.13.2         |
| Beside an icon                 | 12 alone, 13 among others                                             | Measures               |
| Between two icons in one glass | 4 more, so 30 in all                                                  | Measures               |
| Beside words                   | 16                                                                    | Measures               |
| Between two pieces             | 12                                                                    | Measures               |
| To the sides of the window     | 28                                                                    | 2.13.11                |
| Words                          | `label`, and `heading` for the primary action                         | 2.13.4                 |
| Tint                           | The accent, by the law with two colors                                | 2.5.7a, 2.5.7b         |
| Words on the tint              | Black where the luma of the accent is above 195 of 255, else white    | Words                  |
| Tint, switched off             | A gray with the luma of the accent, at 0.45 in light and 0.35 in dark | 2.12.10                |
| Words, switched off            | (60, 60, 67) in light and (235, 235, 245) in dark, at 0.3             | Words                  |

## What is open

- How a tint's brightness is weighed (G45) and in which color space it is laid on (G8) are not known. Here both use the encoded color.
- What floats lies 12 above the tab bar, which is our own choice. The 28 of iOS (2.13.11) are for a toolbar without tabs below it.
- A glass that icons share also answers under one that is switched off. In iOS it does not (2.12.11).
- The gap between two icons in one glass takes no tap. In iOS each reaches to its middle (2.13.10).
- The words of the primary action dim under a finger. In iOS they do not.
- An icon with words shows the icon alone, and an icon is 24 high (G46), as in the plain skin.
- The words of what deletes are red, as in the plain skin. Apple names no color for them on glass (G50).
