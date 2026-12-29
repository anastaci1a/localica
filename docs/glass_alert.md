# Glass alert

How a dialog lies, comes and goes, as a part of the [glass skin](skin_glass.md). It is Apple's alert: the title is bold and the message gray, both begin at the start, and it stands in the middle of the window. When it is open is [the renderer's](opening.md).

## The rule

The skin gives the words their [room](ui_skin.md#interface), measured to baselines, so another font moves nothing. The buttons are fills, not a second glass. They share a row only [if their words fit](opening.md#title-content-and-final-actions).

An alert comes a fifth larger and shrinks to its size while it fades in. Its glass is whole from the first frame, and glass, edge, words and buttons are one picture. It goes by fading alone. Both can be turned round at any moment, and go on from where they are.

The black below it comes and goes on the same spring. Over a sheet the alert is glass too and shows the sheet, and the two blacks add up.

A phone that draws no glass has the same places and the same fade, without the scale.

## The values

The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass). A length there is taken as a dp here. T is 1.19336 times the text size, the line of Apple's font. s is the phone's text scale for that style, but at least 1.

| What                                   | Value                                                | Model            |
| -------------------------------------- | ---------------------------------------------------- | ---------------- |
| Glass                                  | Regular, 320 wide, a corner of 34                    | 2.9.9            |
| Top edge to the first baseline         | s · (18 + T), so 38.3                                | 2.17.1a          |
| Title to message, baseline             | s · (8 + T), so 25.9                                 | 2.17.1b          |
| Last baseline to the buttons           | s · 8 + 16, so 24                                    | 2.17.1c          |
| Beside the words                       | 30                                                   | 2.17.1d          |
| Title, message                         | `title` in the color of text, `caption` in the quiet | 2.14             |
| Buttons                                | 48 high, 16 from the edges, 8 apart                  | 2.9.7            |
| The least beside the words of a button | 12                                                   | 2.17.6a          |
| Coming                                 | Scale from 1.2 to 1, opacity from 0 to 1             | 2.17.2           |
| Going                                  | Opacity to 0                                         | 2.17.3           |
| Spring                                 | 1 and 0.275, both ways                               | 2.17.4           |
| Black                                  | 0.2 in light and 0.48 in dark, on that spring        | 2.17.6, 2.17.19  |
| Over a sheet                           | The sheet stays as it is                             | 2.17.32, 2.17.36 |

## What is open

These are our own choices, and differ from iOS on purpose:

- A dialog answers only once it stands (P6.8), and a tap beside it dismisses it. An alert takes touches while it comes (2.17.4), and none beside it (2.17.39).
- A title without a message stays bold and at the start. Apple's is regular, and centered on one line (2.14.6a).
- One turned round while it goes fades in again at its size. One turned round while it comes goes on shrinking.
- A sheet's black is on the spring of an alert, not on one of 1 and 0.344 (2.17.16), for a skin has one veil.

These are simpler than in iOS:

- The words get smaller with the phone's text, where Apple's stop at the usual size (2.14.6).
- With very large text the glass stays 320 wide (2.9.9), and 12 the least beside the words of a button (2.17.6a).
- Too long for the window: only the message scrolls. The distances do not shrink, and no title of a button does (2.17.6a, 2.17.6c).
- The greatest height is that of [all that opens](opening.md#the-way-out-and-back), not Apple's (2.17.6b, G75).
- Without buttons there are 21 below the last baseline, not 26 (2.17.1e).
- The preferred button is medium, not semibold (2.9.4). Its fill and the gray one are the plain skin's.
- What has a tint keeps it below the black (2.17.35).
