# Glass alerts and sheets

How a dialog and a [sheet](#a-sheet) lie, come and go, as a part of the [glass skin](skin_glass.md). A dialog is Apple's alert: the title is bold and the message gray, both begin at the start, and it stands in the middle of the window. When it is open is [the renderer's](opening.md).

## The rule

The skin gives the words their [room](opening.md#the-room-inside), measured to baselines, so another font moves nothing. The buttons are fills, not a second glass. They share a row only [if their words fit](opening.md#title-content-and-final-actions).

An alert comes a fifth larger and shrinks to its size while it fades in. Its glass is whole from the first frame, and glass, edge, words and buttons are one picture. It goes by fading alone. Both can be turned round at any moment, and go on from where they are.

The black below it comes and goes on the same spring. Over a sheet the alert is glass too and shows the sheet, and the two blacks add up.

A message too long for the window is cut in a straight line above the buttons. A black strip lies there, 2 high and as wide as the glass. It is clear at its top and 0.045 at its lower edge. Over the last 6 of the scrolling it fades out.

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

## A sheet

W and C are the width and the height of the window. T is the safe area at the top and 10 more, where a sheet of the whole height begins. B is the safe area at the bottom.

H is the height of the sheet, and L is how far it has grown: 0 at its first height, 1 at its greatest.

The whole sheet is laid out as wide as the window and drawn smaller by s, with all that lies on it. So every length here is one before s, but for the gap and the way of a finger.

| What                  | Value                                                                                       | Source           |
| --------------------- | ------------------------------------------------------------------------------------------- | ---------------- |
| Gap                   | 8 (1 − L) to the sides and the bottom                                                       | 2.17.12          |
| Scale s               | 1 − 16 (1 − L) / W                                                                          | 2.17.12          |
| H at first            | At most 0.56 (C − T − B) + B, and 0.63 in place of 0.56 where C − T − B is at most 568      | 2.17.15a         |
| H when grown          | C − T, if the content does not fit the first one                                            | 2.17.15          |
| Corners at the top    | 38                                                                                          | Reading          |
| Corners at the bottom | max(X − 14 u, 20). X is the corner of the screen, and u is 1 − H / (C − T)                  | Reading          |
| Spring                | 1 and 0.344, also to the size of new content, after a throw 0.8 and 0.344                   | 2.17.16, reading |
| Gives upward          | H grows by 0.55 of the finger's way at first. At most by 100, and up to C − T + 10          | Reading          |
| Content below its bar | Weaker by 0.85 and softer, on the [edge of the page](glass_buttons.md#the-edge-of-the-page) | 2.18.2 to 2.18.9 |

### From glass to solid

A sheet that has [grown](opening.md#a-sheet) is no glass any more. It turns once L passes 0.5, under a finger, and from the lift on if it goes there by itself. One that closes turns back from the start of its way (2.17.9, 2.17.11).

With [Reduce transparency](skin_glass.md#reduce-transparency) it is solid at every height, and only its shadow and edge light go, at the end of the turn.

| What                            | Value                                                                            | Source          |
| ------------------------------- | -------------------------------------------------------------------------------- | --------------- |
| Its color                       | 255, in dark 28 28 30                                                            | 2.19.18         |
| With sections                   | 242 242 247, in dark 28 28 30                                                    | Blocks: 5       |
| To solid                        | The color comes below the glass, on 1 and 0.344. Then the glass is gone          | 2.17.9, 2.17.11 |
| To glass                        | The glass is there at once, and the color goes on the same spring                | 2.17.11         |
| What lies on it, under a finger | Changes in one frame, at the start                                               | Reading         |
| What lies on it, after a lift   | Changes with the color, on the same spring                                       | Reading         |
| Its ground, under a finger      | Covers the glass and its edge light in that frame too, and is clear again in one | Reading         |
| Its ground, after a lift        | Is not seen apart from the color below                                           | Own choice      |
| The light of the finger         | Ends at the start                                                                | Reading         |

What changes on it is the block of a [section](skin_glass.md#sections), the gray of a [pressed row](glass_presses.md#the-rule), the X and the check mark. A block and a gray have two colors, of which one fades in while the other fades out. A button goes from its [flat numbers](skin_glass.md#glass-on-glass) to the full ones.

The ground is that of the list on the sheet, and has its color. Under a finger to solid it hides the glass, and only the shadow is still seen until the color below is whole. To glass it is gone at once, so the color is seen to go.

Every sheet here holds a list. One without has no ground to draw.

All of it can turn round on the way, and goes on from what is seen. A finger that trembles around the middle turns the ground each time, as in iOS.

The glass shows the color as it would a page. So at the end of a turn after a lift it is up to 5 of 255 away from it, in dark 8, and goes in one step.

The content takes the whole of B inside the sheet. A notice has the same edge, at its button.

The edge is taken out of the content by a program that reads it, because a gradient alone [scatters](skin_glass.md#how-glass-is-drawn) nothing of a dark picture. It runs only as far as the edges go, and only while one is there. Before Android 13 a gradient does it.

The content is blurred together with the glass below it, as in iOS, so what is soft hides what is sharp. For this the glass is recorded once more, without what lies on it, and the edge keeps its pixels until the glass is drawn anew. Glass that flies offers none, and glass without an edge records nothing more.

### Its bar

A sheet has an X, its title and a check mark at its top, and no button below. It is whole in the first and the last frame, moves with the sheet, and never forms or fades (2.17.16, 2.17.17). Buttons and title are those of the [header](glass_buttons.md). In brackets is what holds in windows wider than 402.

| What                       | Value                                                                                                                       | Model                      |
| -------------------------- | --------------------------------------------------------------------------------------------------------------------------- | -------------------------- |
| Buttons                    | Round, 44, from 16 to 60 (20 to 64) below the sheet's upper edge, and 16 (20) from its sides                                | 2.12.7, 2.14.9e, 2.17.43   |
| X                          | At the start, in the color of text, on [flat glass](skin_glass.md#glass-on-glass), on a grown sheet on full, without a tint | 2.13.1, 2.13.17, 2.13.19   |
| Check mark                 | At the end, white, on such glass of its own in the accent                                                                   | 2.5.7b, 2.13.7, 2.13.18    |
| Check mark, switched off   | The gray tint and the color of a [button that is off](glass_buttons.md#the-values)                                          | 2.12.9 to 2.12.11, 2.13.16 |
| Title                      | `title`, in the middle of the bar and of the row, never large                                                               | 2.14.9a, 2.14.9i           |
| Title too near to a button | 12 after the X. It is cut, never smaller, and gone below 75                                                                 | 2.14.9b to g, 2.17.44      |
| Content                    | Begins at 70 (74), and goes on below the bar when scrolled                                                                  | 2.17.43                    |
| Line of the edge           | At 60 (64), so 10 above the lower edge of the bar                                                                           | 2.18.12, 2.18.13           |
| The edge comes and goes    | Only while content lies below the bar, in 0.35 s, and in 0.2 s under a finger                                               | 2.18.17, 2.18.18           |
| From right to left         | The bar is mirrored, the signs are not                                                                                      | 2.13.19                    |

The glass of the buttons shows the sheet as it is drawn: its glass, and on it the content with its edge. For this a layer of its own holds the two, without the bar. Android draws it anew only when one of them changes, so never at rest. Glass without a bar has no such layer.

The row is as high as the title with its room, 54. So `signs` leaves 11 (15) above it and 5 below.

## What is open

These are our own choices, and differ from iOS on purpose:

- A sheet grows if its content does not fit, and no other does. In iOS the app says which heights it has.
- A dialog answers only once it stands (P6.8), and a tap beside it dismisses it. An alert takes touches while it comes (2.17.4), and none beside it (2.17.39).
- A title without a message stays bold and at the start. Apple's is regular, and centered on one line (2.14.6a).
- New content changes the size of an alert on its spring, 1 and 0.275. Apple lays it out anew at once.
- One turned round while it goes fades in again at its size. One turned round while it comes goes on shrinking.

These are simpler than in iOS:

- A throw takes a sheet no higher than a finger can, and never off the bottom.
- Above its highest place a sheet returns on 0.8 only if it is itself as fast as a throw. In iOS the finger has to be.
- The words get smaller with the phone's text, where Apple's stop at the usual size (2.14.6).
- The color below the glass is that of the ground, also with sections. In iOS it is 255 there in light (2.17.9, 2.19.18).
- With very large text the glass stays 320 wide (2.9.9), and 12 the least beside the words of a button (2.17.6a).
- Too long for the window: only the message scrolls. The distances do not shrink, and no title of a button does (2.17.6a, 2.17.6c).
- The greatest height is that of [all that opens](opening.md#the-way-out-and-back), not Apple's (2.17.6b, G75).
- Without buttons there are 21 below the last baseline, not 26 (2.17.1e).
- The preferred button is medium, not semibold (2.9.4).
- What has a tint keeps it below the black (2.17.35).
- A finger on the content of a sheet leads it by its way in the window. Apple counts that before s, so there the sheet runs a little ahead.

These are not known, and something stands in for them:

- The outline, size and stroke of Apple's two signs (G46). Here they are Material's `Close` and `Check` in a box of 24.
- How iOS fits the color of the X to its glass (G43), and where exactly it cuts a long title (G88).
- The bar with large text. Here the title makes its row higher, as in the header of a page.
- That SwiftUI puts cancel at the start and tints confirm was read, not run (G113). That an X alone stands at the start too is our own choice.
- How large a menu is that opens from a sheet. Here it keeps its size, and its button flies as large as it is seen.
- Whether all of the glass shrinks with a sheet. Here its blur, bend, shadow and edge light do, as what lies on it does (2.17.12).
- A sheet on a phone on its side or on a tablet (G69). Here it follows the same rules, and never grows.
- Whether the ground of a `UICollectionView` changes in the frame of what lies on it. It was read for a `UITableView`. Here it always does.
- What the ground does after a lift. Here it is not seen apart from the color below. In iOS it may fade too, and hide the glass sooner.
- Whether the ground hides the edge light at once with Reduce transparency too. Here that stays until the end of the turn.
- How buttons change after a lift. Here their numbers change, where iOS may fade in new glass over the old. No reading shows that with Reduce transparency.
- Whether a sheet that a button closes turns as after a lift. Here it does.
- What a finger does that catches a sheet while it turns. Here what lies on it jumps if caught in the half it leaves, and else goes on softly.
- Whether a grown sheet has a shadow. Here that goes once the color below is whole.
- Whether the light of the finger fades as it ends. Here it does.
- Whether a finger that turned a sheet back to glass lights it. Here only the next one does.
- How a grown sheet closes by its X. Here it also gets its gaps back and turns to glass on the way.
- Whether the scroll bar shows while a sheet grows. Here it does for a finger on the content.

These are still missing from a sheet:

- Its edge is always the veil, and never the [shade](glass_buttons.md#veil-or-shade).
- Its gap stays 8 below a height of 100 too, where Apple's grows up to 28 (2.17.13).
