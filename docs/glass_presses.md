# Glass presses

What a finger does to rows and buttons, as a part of the [glass skin](skin_glass.md). Nothing there has a ripple. What the glass itself does is [on its own page](skin_glass.md#under-a-finger), and shows besides.

## The rule

The material a thing lies on says how it answers. One indication serves them all, and each kind is a set of values for it: a gray below the words, how much is left of the words, and the times.

| Thing                                        | Where                                                      | Answers as                                                                                             |
| -------------------------------------------- | ---------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| A row, a switch, a pick                      | On the page                                                | A row of a list                                                                                        |
| The same                                     | In a sheet, a dialog or a notice, or in a list that floats | A row on glass, and in a sheet that [turned solid](glass_alert.md#from-glass-to-solid) a row of a list |
| A tile                                       | On the page, or in a sheet or a dialog                     | A tile                                                                                                 |
| A row of a [section](skin_glass.md#sections) | On the page, or in a sheet or a dialog that is solid       | A row of a list                                                                                        |
| The same                                     | In a sheet or a dialog of glass                            | A row in a block on glass, and in a sheet that turned solid a row of a list                            |
| An item                                      | In a menu                                                  | A row of a menu                                                                                        |
| The title of a [submenu](opening.md#a-menu)  | In the submenu                                             | The title of a submenu                                                                                 |
| A button                                     | On the page                                                | A gray button                                                                                          |
| The primary action                           | On the page                                                | A filled button                                                                                        |
| Any button                                   | In a sheet, a dialog or a notice                           | A pill of an alert                                                                                     |
| A button with or without words               | On glass that floats                                       | Words on glass                                                                                         |
| A tab                                        | In the tab bar                                             | Nothing, because its [mark](glass_controls.md#the-mark-of-the-tab-bar) answers                         |

While a sheet turns solid after a lift, the gray of its pressed row fades from the one to the other.

Among the final actions of a dialog a finger [slides](opening.md#touches) from pill to pill, also from the words (2.19.8, 2.19.25, 2.19.26). It does so among the items of a menu too.

A menu has one gray for all its items. It comes when the finger has rested for 0.15 s, or at the lift if that is sooner. It is in its place at once, glides from item to item, and goes where it is (2.19.4 to 2.19.8a).

It glides only while more than 0.05 of it is left. The title of a submenu has a gray of its own, so the shared one never glides to it or out of it. All 62 of the title take the finger, and the 10 below its line take none ([issue 172](https://github.com/anastaci1a/localica/issues/172)).

A menu that scrolls does so once the finger is 10 from where it rested, and nothing is chosen then (2.19.7).

A finger that slides feels a tick at each new item of a menu and each new pill of a dialog, 0.04 s apart at least. The one it starts on gives none, and the first item of a menu never does (2.19.10).

No finger presses the row of a switch or a slider (2.19.20 to 2.19.22).

Glass cuts the gray of a row at its edge, and a block that of its first and its last row (2.19.3).

On a solid surface all of this is the same, but for a button there that floats: without the light of the glass a press would not show in dark, so it answers as a filled button.

At rest nothing is drawn for this. Only a button in what opens is in a layer, so that its fill can fade and the glass below it stays. While a finger rests nothing moves, so no frame is drawn for it.

While the gray of a menu glides or fades, the items over it are drawn anew in every frame.

## The values

Where there are two values, the first is for light and the second for dark. The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass). A length there is taken as a dp here.

| Kind                      | A press makes                                                                                                                               | Comes                    | Goes                                              | Model                                                          |
| ------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------ | ------------------------------------------------- | -------------------------------------------------------------- |
| A row of a list           | A gray over the whole row, (209, 209, 214) and (58, 58, 60)                                                                                 | At once                  | At once, and after a tap in 0.25 s                | 2.19.1 to 2.19.8                                               |
| A row on glass            | A see-through gray over the whole row, black at 0.12 and white at 0.11                                                                      | At once                  | At once, and after a tap on a spring of 1 and 0.3 | 2.19.3 to 2.19.8, 2.19.17                                      |
| A row in a block on glass | The same, with black at 0.064 and white at 0.053. Together with the [block](skin_glass.md#sections) that makes the 0.12 and 0.11 above      | As above                 | As above                                          | 2.19.17, 2.19.18                                               |
| A tile                    | Picture and words together times 0.2 and 0.4, without a gray                                                                                | On a spring of 1 and 0.5 | On the same                                       | [Issue 176](https://github.com/anastaci1a/localica/issues/176) |
| A row of a menu           | One shape behind them all, black at 0.084 and white at 0.12, 10 in from the sides, with a corner of 22. It glides on a spring of 1 and 0.18 | On a spring of 1 and 0.3 | On the same, 0.1 s after a lift                   | 2.19.1 to 2.19.9, 2.19.12                                      |
| The title of a submenu    | The gray and the corner of a row of a menu, 10 in from all four edges, so as high as an item                                                | At once                  | At once                                           | [Issue 172](https://github.com/anastaci1a/localica/issues/172) |
| A gray button             | Words times 0.75, in light only. Fill times 0.75, or with white at 0.05                                                                     | At once                  | In 0.25 s                                         | 2.19.5, 2.19.6, 2.19.11                                        |
| A filled button           | Words times 0.75. Fill times 0.75, or with white at 0.2                                                                                     | At once                  | In 0.25 s                                         | 2.19.5, 2.19.6, 2.19.11                                        |
| A pill of an alert        | Fill times 0.4, words as they are                                                                                                           | In 0.1 s, eased          | On the same, from the full gray                   | 2.9.6, 2.19.1 to 2.19.6                                        |
| Words on glass            | Words times 0.75, in light only                                                                                                             | At once                  | In 0.47 s                                         | 2.11.19, 2.11.20                                               |

A pill eases on the curve (0.42, 0, 0.58, 1). Each way starts at its beginning, whatever is seen then, so a quick tap shows the full gray too. A tile turns round where it is and as fast as it is. Any other press has come in full before it goes.

Glass that swells and lights up starts with the first frame after the touch, so a short tap shows too ([its values](skin_glass.md#under-a-finger)). One that ends before that frame shows nothing, as in iOS.

What has a keyboard's focus or a pointer over it has the color of the text at 0.1 on it, as in Material.

## What is open

These are our own choices. iOS has no such thing, or it was not read, or we differ on purpose:

- The gray of a menu is still there below the finger in light, where iOS loses it ([its limit](skin_glass.md#under-a-finger), G95).
- A button in the content of a sheet is a pill of an alert, as in a dialog (G32). In iOS a sheet has gray buttons too (2.19.14).
- A button in a notice is such a pill too, and a row on glass that floats is one of a sheet.
- A button on a solid surface that floats is a filled button, also a plain one. In iOS without glass a plain one is a gray button (2.7.2).
- The gray of a row on the page fades after a tap. In iOS it stays while a page opens, and fades with the way back (2.19.9).
- For that the renderer would have to know which row opened a page, and to have a way back that takes time.
- Any item of a menu keeps its gray for 0.1 s after the lift. In iOS that is known of one that keeps the menu open (2.19.9).
- An item with a submenu opens it at the lift alone. In iOS it also does so when a finger rests on it (2.19.13, G91).
- A finger that rests on the title of a submenu for 0.5 s does nothing more. In iOS that leads back, with a tick ([issue 172](https://github.com/anastaci1a/localica/issues/172)).
- A tap on the title that is shorter than 0.15 s shows its gray for a frame. Whether iOS does is not known.
- A tile fades as on the start page of Music. In its library, which ours follow otherwise, a tile shows nothing under a finger.
- The spring of that fade holds if Music is built for a current iOS, which was not read. Else it is an ease of 0.35 s.
- A tap on a tile that is shorter than Android's 0.1 s shows no fade. Whether iOS shows one is not known.
- The strip between the picture and the words of a tile takes a finger, as in the library of Music. On its start page that is not settled.
- The press that opens a menu does not go on into it, because our menus open at the lift (2.19.25).
- A finger that starts on words that fit chooses as soon as it is on a pill. When iOS lets it is not known (2.19.26, G110).

These are simpler than in iOS:

- The wait in a page or a sheet that scrolls is Android's 0.1 s and the next frames, not 0.15 s (2.19.4).
- A finger that slides off its thing has let go of it for good, but for the pills of a dialog and the items of a menu (2.19.8).
- It lets go at the edge of the touch area, not 70 outside (2.19.8).
- At accessibility text sizes a moving finger in a dialog also takes its first pill. In iOS one must be lit already (2.19.25).
- In light, iOS takes 0.12 off each color of the glass below a row (2.19.17). Ours is up to 10 of 255 lighter, over black.
- Dark words get no white mixed in: 0.1 on a gray button (2.19.11), and the same on glass.
- An icon among several on one glass dims as words do, not to 0.2 and 0.4 (2.11.19, G35).
- The gray of a menu is a flat color, not a matrix on what lies below (2.19.12, G8).
- That is up to 8 of 255 off on gray glass, and colors get no stronger. The matrix would need the glass drawn once more.
- A tick is as strong as the phone makes it. In iOS it has a strength of 0.4, which Android cannot set (2.19.10).
