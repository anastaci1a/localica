# Principles

Eight principles carry everything else. Every rule below follows from one of them. A new case is settled by asking which principle it falls under, before any rule is added.

| No. | Principle                                                 | What it means                                                                                                                      |
| --- | --------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| P1  | The app says what, never how                              | A screen is data: what things are and what they are called. It has no field for a size, a color, a material or a movement.         |
| P2  | The skin says how, from a few basics                      | Look and feel are a skin, separate from the UI system. A skin gives six basics and four places, and everything above them follows. |
| P3  | The description wins                                      | What is shown moves toward what the app describes. Nothing stays that the description does not contain.                            |
| P4  | One thing stays one thing                                 | What has the same id is the same thing, wherever it is shown. What names the same place shares it.                                 |
| P5  | Nothing jumps                                             | Every change starts from where things are and from how fast they move.                                                             |
| P6  | A touch acts on what was seen, and a finger has one owner | Nothing is hit that was not under the finger when it landed, and no two things fight over one finger.                              |
| P7  | One way for each thing                                    | Whatever happens in more than one place is built once and used everywhere.                                                         |
| P8  | Proven, or judged by eye, never guessed                   | Each part says how we know it is right. Nothing is right because it was assumed.                                                   |

## P1. The app says what, never how

| No.  | Rule                                                                                                                                                             |
| ---- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P1.1 | A screen is described as data: what things are, never how they look.                                                                                             |
| P1.2 | No screen adjusts a single element. A new need becomes a new role that every skin handles.                                                                       |
| P1.3 | The group decides how its elements look. A button, a menu item, a row and a tab are one thing in different groups.                                               |
| P1.4 | What looks special is an ordinary kind. The mini player is an accessory of the tab bar and shrinks with it. The song scrubber is a media slider without a thumb. |
| P1.5 | The UI system contains nothing about music. It can be used by itself before a backend is connected, and by another app.                                          |
| P1.6 | Every color has a light and a dark value. A screen never mentions either.                                                                                        |
| P1.7 | Everything a gesture can do is also possible with a screen reader. The renderer adds this by itself.                                                             |

## P2. The skin says how, from a few basics

| No.   | Rule                                                                                                                                                                                                                                                                                              |
| ----- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P2.1  | Glass is one skin. A skin gives materials, shapes, text styles, colors, spacing and motion, and says once where every menu, every sheet, every dialog and every notice rests. A recipe for every kind follows from these, and a skin replaces a recipe only where the default is not good enough. |
| P2.2  | Touch, appearing and changing content belong to the material.                                                                                                                                                                                                                                     |
| P2.3  | A skin remembers nothing, so it can be changed while something moves.                                                                                                                                                                                                                             |
| P2.4  | Times belong to the skin: the springs, the ease and time of an automatic scroll, and how long a hold takes, which the skin also shows as the lift.                                                                                                                                                |
| P2.5  | Whether glass lies on glass is for the skin to say, because no screen names a material (P1.1).                                                                                                                                                                                                    |
| P2.6  | A control on a sheet keeps one style for the sheet's whole life. Glass controls in front of a sheet are there only while it has settled and no finger holds it, both. They appear last, the way glass appears by itself in the skin, mounted inside the sheet, and they leave inside it.          |
| P2.7  | In a menu the icon comes before the label.                                                                                                                                                                                                                                                        |
| P2.8  | Only the glass engine uses low-level drawing, and only with a measurement that shows the need.                                                                                                                                                                                                    |
| P2.9  | Round corners inside one another share a center: the outer radius is the inner one and the gap between them, and none is below 0. This holds at a corner where the gap is the same on both sides. Elsewhere a thing keeps its own corner.                                                         |
| P2.10 | What is a button looks like one: its words stand in a pill, and text alone is never a button. An icon may stand alone, and so may a link. A row of a list or a menu that can be tapped is no button and stays a row.                                                                              |
| P2.11 | The color of a button says what it is for. The main action has the accent as its fill, and what opens has at most one such. Any other is a gray pill. One that destroys something is a gray pill with red words, and is never the filled one.                                                     |
| P2.12 | What a skin does not decide is the same in every skin.                                                                                                                                                                                                                                            |

## P3. The description wins

| No.  | Rule                                                                                                                                                                                                                                                                                                                                        |
| ---- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P3.1 | The description always wins. What the renderer shows moves toward it, and nothing stays that it does not contain. Menus and focused views are the one exception: the UI system opens them from what the description holds, closes them when that goes, and tells the app only what was chosen.                                              |
| P3.2 | A screen is a function of its state. It answers an event at once. Slow work runs in the backend.                                                                                                                                                                                                                                            |
| P3.3 | The renderer owns fingers, scrolling, the keyboard and movement. The app hears one event when a finger is done, and none before. While a finger moves a slider or a switch, its value is live: what follows it is computed anew by functions that only compute, without a new description. If the finger is taken away, everything returns. |
| P3.4 | A parent that closes takes its children along. This follows from P3.1: the child of something that is no longer described is not described either.                                                                                                                                                                                          |
| P3.5 | Back closes the innermost open thing, or returns to what it showed before. If nothing is open and the header of the page has collapsed, Back first brings the full header back, by an automatic scroll to the top. Otherwise the screen itself is dismissed.                                                                                |

## P4. One thing stays one thing

| No.  | Rule                                                                                                                                                                                                                                                                                               |
| ---- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P4.1 | The same id is the same thing. It moves to its new place instead of fading, also from a source into what opened from it.                                                                                                                                                                           |
| P4.2 | The description says how a content changes, in one of three ways: the same items in new places slide (P4.1); a group with a new id in the same place is another content and changes by the skin (P4.3); a group marked live swaps at once.                                                         |
| P4.3 | One place, one container. If a place shows something else, the container stays and its content changes. Its shape moves only if the size differs. In glass, the container is the glass.                                                                                                            |
| P4.4 | P4.3 for popups. Open are at most one large glass, a sheet at part height, and one small, a dialog or a menu, with its submenu as a second over it. A sheet or dialog in place of another takes over its glass. Another menu or a dialog closes an open one. What fills the screen does not count. |
| P4.5 | There is one notice for the whole app. The selection and the notices name the same place, so they share one glass.                                                                                                                                                                                 |

## P5. Nothing jumps

| No.  | Rule                                                                                                                                                                                                                                                                                                                                        |
| ---- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P5.1 | Turning round starts from the current place and speed. What a finger takes is where the finger is, at once, or moves with it from its own place.                                                                                                                                                                                            |
| P5.2 | An opening can follow a finger: a hold, a pull, a drag. Letting go before the commit point turns it round. At the commit point nothing jumps.                                                                                                                                                                                               |
| P5.3 | Only sizes and gaps change; places follow. Each part sits after the one before it, so parts cannot overlap, whatever the timing. A part that leaves shrinks to nothing and fades; arriving is the reverse. In a grid or a reorder, items travel to their places and may cross (P4.1). A group that follows something appears already there. |

## P6. A touch acts on what was seen, and a finger has one owner

| No.  | Rule                                                                                                                                                                                                                                                                                                     |
| ---- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P6.1 | A touch belongs to what was under it at the start. If that disappears or is switched off, the touch does nothing. Where only one thing can take a finger, it answers from the first sample.                                                                                                              |
| P6.2 | One finger has one owner. The innermost thing that wants its direction gets it. When what scrolls reaches its end, the rest of the movement passes to what lies behind it, as standard scrolling does. Nothing else changes owner before release.                                                        |
| P6.3 | A thing that is opening or closing keeps its own gestures, on the box it has at that moment, so it can be caught from where it is (P5.1). A tap inside the box of a closing thing does nothing and never reaches what it covers. Everything outside the box belongs to what lies below.                  |
| P6.4 | A finger belongs to what it lies on, at once if nothing else can take it now. Else nothing shows until it moves, rests or lifts. Its first movement decides by direction, after a short distance; a rest or a lift is for what lies below. Rows, buttons and holding (P2.4) never keep it from a scroll. |
| P6.5 | What is wholly covered takes no touch. A visible sliver always does: the clear window carries no spacing of its own.                                                                                                                                                                                     |
| P6.6 | There is no swiping between tabs. Sideways belongs to shelves and sliders.                                                                                                                                                                                                                               |
| P6.7 | A control that can be dragged, such as a slider, keeps a finger from its first answer until the lift. Where something can scroll, it answers to a first movement sideways, a rest or the lift. Its row is not pressed.                                                                                   |
| P6.8 | The controls of a dialog answer only once it stands, because what it asks must be seen first.                                                                                                                                                                                                            |
| P6.9 | One finger acts at a time, except that a second finger may turn a scroll into a pinch.                                                                                                                                                                                                                   |

## P7. One way for each thing

| No.  | Rule                                                                                                                                                                                                                                                                                                      |
| ---- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| P7.1 | Everything that opens is a screen. A menu comes from its element, and a sheet and a dialog from none. All open and close through one shared way. There is no other way.                                                                                                                                   |
| P7.2 | Holding is one behavior for every item: it opens the item's focused view, or in a reorderable group it picks the item up. Resting on what can be neither held nor dragged decides nothing.                                                                                                                |
| P7.3 | There is one way for a view to scroll by itself, used wherever a view is sent somewhere.                                                                                                                                                                                                                  |
| P7.4 | All short messages come through one notice system. A notice only confirms something that worked. An error shows where it happened, or in a dialog.                                                                                                                                                        |
| P7.5 | One renderer serves all skins, built on standard Compose. Nothing is built outside it, glass aside. Lists use the standard scroll and its item animation. Controls that a finger drags share one small helper written with the standard touch API. Back is one event, and the system draws its own swipe. |

## P8. Proven, or judged by eye, never guessed

| No.  | Rule                                                                                                        |
| ---- | ----------------------------------------------------------------------------------------------------------- |
| P8.1 | What can be proven or checked is written down as a rule. What must be felt only says how it is judged.      |
| P8.2 | The contract comes first, then the algorithm with its proof, then code that is shown to match it.           |
| P8.3 | No number for feel, time or size is invented. It is measured on a phone.                                    |
| P8.4 | The work is cut into milestones. Each is something to hold and judge, and the next starts only after a yes. |
