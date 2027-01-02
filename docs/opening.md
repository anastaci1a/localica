# What opens

How a sheet, a dialog, a menu and a notice open over a page, lie there and close. This is a part of the [renderer](ui_renderer.md), and it is the same for everything that opens (P7.1 of the [principles](principles.md)).

## The way out and back

Everything that opens is a screen. A menu grows out of the element it comes from, its source, and shrinks back into it. A submenu does so from its item. In the glass skin a menu is [one piece with its button](glass_flight.md) on the way. The skin draws the [way between the two](ui_skin.md#purpose).

A sheet, a dialog and a notice have no source. Each is whole from the start. A sheet [slides](#a-sheet) in from below the window and out again.

By default the other two slide in a short way from the edge they rest near and fade in, and leave the same way. In the middle of the window they come from below. A dialog in the glass skin [does otherwise](glass_alert.md).

An app describes a sheet or a dialog with [`opens`](ui_spec.md#purpose), and a notice with `notice`. Each is open for as long as it is described. A menu is described on its owner, an action or a choice. The renderer opens and closes it by itself.

| Contract line    | What opens                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show an opened screen over the page                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
| Given            | What is open, or nothing: its kind, its screen and what lays that out, its source if it has one, and what it lies on. What cancels a sheet or a dialog and what confirms it are its [final actions](#title-content-and-final-actions)                                                                                                                                                                                                                                                                                     |
| Can be           | Closed, opening, open or closing, and turned round at any moment                                                                                                                                                                                                                                                                                                                                                                                                                                                          |
| Reports          | The events of its elements. `Dismissed` with its id for what cancels it, a tap beside it, a sheet that a finger sends away, and a screen reader's dismiss                                                                                                                                                                                                                                                                                                                                                                 |
| Always true      | Its closed end is its source while that is in view, and never jumps. The title and the final actions stay, and what does not fit between them scrolls. Its words keep [one room](#the-room-inside) to its edges. While it is open, all but a notice is a pane with its title, and what that covers is not read                                                                                                                                                                                                            |
| Relies on        | The skin's `appear`. Compose: a later sibling with pointer input takes the touch from those below, and what the first pass consumes reaches no control inside. A finger that lifts counts as a tap however far it went, unless its drag is taken. A touch taken in a `clickable` silences that, but no scroll, even one held back                                                                                                                                                                                         |
| How it is proven | [`OpeningTest`](../ui_renderer/src/test/kotlin/io/github/anastaci1a/localica/ui/renderer/OpeningTest.kt): the closed end, where a sheet goes. [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt): the way from a source, into one that moved, with one out of view, and without one, two turns, sliding, a sheet's bar and growth, and for a sheet and a dialog the touches, the pane, the parts, the room, the fade, the finger, and another in its place |
| How it is judged | By eye: the travel, the veil, the three parts and the bar of a sheet. By hand: turning it round, a finger on a sheet, and what a screen reader says and where it goes                                                                                                                                                                                                                                                                                                                                                     |

The skin chooses once for each kind [where it rests](ui_skin.md#interface): beside its source, over it, or at one spot of the window. The menu of a choice lies over its value in every skin, and one that can take its button along over that. All but a menu always rest at a spot, for they have no source.

A sheet lies at the bottom of the window in every skin. The skin says in which shape, how far from the edges, how high at most and how high when it has grown ([`Low`](ui_skin.md#interface)). It reaches below the system's bar, and its content ends above that.

A sheet is laid out as wide as the window and drawn so much smaller that its gap is free. So its lines break as they would without one, and a button in it is smaller than one on the page.

A notice is at the bottom too, and a dialog in the plain skin. In the glass skin a dialog is in the middle.

All else stays a `spacing.edge` inside the safe area, and a menu `spacing.menu.edge` above and below. But a notice has the sides of [what floats below it](ui_skin.md#purpose), and what lies over its source stays only inside the safe area.

A menu is as wide as its widest item, between the two widths that the skin gives, and all else as wide as the skin says.

Each is as tall as its content, but at least as large as a source it lies over, where the window allows it. One that takes a button of a `Toolbar` along has its own size.

A dialog or a menu can lie over a sheet, and all three over a notice. What an item opens lies over its menu, which still closes. Behind a sheet and a dialog lies a veil that dims.

A skin can dim the page behind the menu of a row too. No other menu dims anything, nor does a notice.

## What lies behind

A surface can show [what lies behind it](ui_skin.md#purpose), so the renderer records that for each one, and never the surface itself:

| Surface                      | What is recorded for it                                                                                                                                                               |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| A bar and what floats        | The page, as the skin lets it [fade](ui_skin.md#where-a-page-ends)                                                                                                                    |
| A sheet, a dialog and a menu | The page with its bars, what floats over it, a notice, and the veil of the thing. For the last two also an open sheet with its veil, and for the first two the menus that still close |
| A notice                     | The page with its bars, and what floats over it                                                                                                                                       |

A layer keeps commands and no pixels, but for the page under a sheet. So the same page can be in several of them. Glass is drawn once more for each other glass that shows it. A submenu also shows its menu. The menus of two owners that travel at once do not show each other.

What moves such a page moves its layer and draws nothing anew. So the drawing of a page never holds its place. Nor is it recorded anew while a sheet beside it grows.

The page under a sheet keeps its pixels, because each frame shows it in the window and in the glass of the sheet, each in a cut of its own. Android keeps what a program drew, such as the glass of a bar, for one cut only. So both would run every program of the page anew.

The pixels take 4 bytes each, 10 MB in a window of 1080 × 2340, and only while the sheet shows the page. When the page changes, it is drawn into them first, which is one large pass more.

## Title, content and final actions

A sheet and a dialog have three parts:

- The title. How it looks is the skin's.
- The content, which alone scrolls.
- The final actions: what cancels it, and after that what confirms it, if anything.

Two final actions share one row in equal halves, and the last one is at the end. If the words of one do not fit its half on one line, they are stacked. Each is then as wide as the row, with the last one on top.

What confirms is the main one. What cancels is it if it stands alone (P2.11). How a button looks is the skin's (P2.10).

A skin can give a sheet [signs](ui_skin.md#purpose) in place of the words. Then the title and both actions are one bar at the top, and nothing is at the bottom:

- The sign that cancels is at the start, also if it is alone. The one that confirms is at the end, and the title is between them.
- The bar is the row of the [header](ui_renderer.md#purpose), with its buttons and its small title. Its glass or its tone follows the sheet.
- A screen reader hears the words of the app: what cancels, the title, what confirms, and then the content.

- Large text or a long word: the actions are stacked, and words too long for the whole width go on in the next line.
- A low window or an open keyboard: the content gets what the other two leave, perhaps nothing. Actions that are too tall for the window scroll.

A dialog cuts its content at the other two parts. In a sheet and a notice the content goes on below them and [fades](ui_skin.md#where-a-page-ends) there. Its first and its last row still end clear of them.

What fits in a dialog does not scroll, so its buttons answer [at once](ui_renderer.md#purpose). In a sheet all wait as on a page that scrolls, for the finger may mean the sheet.

A menu shows no title and has no final actions, so all of it scrolls, but for the title of a submenu that [stands for its item](#a-menu).

A notice shows no title either, and its button is its one final action, so only its words scroll, and fade at the button. A finger scrolls them only toward their end, for the other way slides the notice.

## The room inside

The words in what opens keep one room at the left, at the right and at the top. At the top it counts to the letters, not to their line. Where words come last, it is also the room below their letters.

A skin can give words a [room of their own](ui_skin.md#interface), as the glass skin does [in a dialog](glass_alert.md). Else it gives the corner and `spacing.edge`, and the room follows. It puts the corner of the words as far from the round one as a button is, a `spacing.edge`:

$$
\text{room} = \text{edge} + \max(\text{radius} - \text{edge}, 0) \cdot \left(1 - \frac{1}{\sqrt{2}}\right)
$$

- The radius is that of the two top corners. If they differ or have no fixed size, the room is the edge.
- The font says how high its capitals are, so the room holds in every font and text size.
- Titles, the words of a row, a switch and a slider keep it, and centered words at least it. A row still answers a finger over its whole width.
- The words of a notice look the same whether or not they answer a tap.
- A button follows the corner itself (P2.9), so it stays an edge from the sides and the bottom.
- A switch or a picture in the last row ends below the words beside it, so there the room lies below it.
- A very large line can need more room above its letters than this. They then lie lower, and nothing is cut.
- A skin can leave `spacing.menu.ends` free above and below the items of a menu. That scrolls with them, and takes the place of this room there.
- The title of a submenu lies above what a skin leaves free there.
- A row that can be tapped is at least `spacing.touch` high, or `spacing.menu.height` in a menu. If it is alone, its words lie in the middle.
- A text lies one `spacing.gap` below a title or another text, for they belong together. The room down to the final actions is larger.

## A sheet

A sheet has one place, or two if its skin lets it grow (`Low.tall`) and its content does not fit the lower one. That is asked of the lower one also while the sheet is higher. The app says nothing of this.

How far a sheet is from its lower place is one number, from which its height and its gaps follow. The veil is as strong as the share of the way that the sheet has come.

By itself the sheet goes on as the skin's [`slide`](ui_skin.md#interface) says, and a finger moves it at any time. It turns round where it is, with the speed it has.

| The finger moves                                                    | What follows it                                                             |
| ------------------------------------------------------------------- | --------------------------------------------------------------------------- |
| On the title or the final actions, also where they are a bar        | The sheet, wherever its content stands                                      |
| Up on content that is at its top                                    | The sheet to its higher place, then the content                             |
| Down on content that is at its top, or too short to scroll          | The sheet, and on the way up again the sheet to its place, then the content |
| Up on the content and down again                                    | The content to its top, then the sheet                                      |
| On content that was below its top when the finger came down         | The content alone                                                           |
| On the thumb of its [scroll bar](ui_renderer.md#purpose)            | The content alone                                                           |
| First sideways on a slider, on a switch or on what scrolls sideways | That alone                                                                  |
| First up or down on one of these                                    | The sheet or the content, as beside it                                      |
| As a second one                                                     | Nothing. The first one leads until it lifts                                 |

Content that goes on by itself stops at its top and never moves the sheet. For 0.4 s after a finger moved the content, the next one means the content too, unless the sheet is on its way. Final actions that are too tall for the window scroll, and count as content.

Past its highest place a sheet gets higher still, also by content too short to scroll. It follows ever less, up to what the skin lets it give (`Low.gives`) and the window has room for. A list then shows more, and below shorter content the ground goes on.

A finger that came down on a button of the bar and moves the sheet reports nothing of the button (P6.2).

A sheet that is let go goes to one of its places or away: to what is nearest to where it would be 0.099 s later, at the same speed. At 1000 dp in a second or faster only what lies further on that way counts, or else the last there. These are the numbers of iOS.

Its speed is that of the finger, as far as it follows there. All that Android packed into one event counts, so a late frame takes nothing from a throw. A finger that rests for 40 ms before it lifts has none.

One that goes away reports `Dismissed`, and goes to its lower place if the app still describes it.

## A notice

| Contract line    | A notice                                                                                                                                                                                                                                                                                        | A finger on it, `slides`                                                                                                                                                                                                                                                           |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say that something worked, for a while, and offer to take it back                                                                                                                                                                                                                               | Slide the notice away, or hold its time                                                                                                                                                                                                                                            |
| Given            | The [`notice`](ui_spec.md#purpose) of the outermost screen, the height of the tab bar with what floats above it, and the phone's setting for more time                                                                                                                                          | The fingers on the notice, and `spacing.touch`                                                                                                                                                                                                                                     |
| Can be           | Closed, opening, open or closing                                                                                                                                                                                                                                                                | Resting, or sliding it                                                                                                                                                                                                                                                             |
| Reports          | `Tapped` of its action, and with its own id if its words answer. `Dismissed` with its id, once, when its time is up or a screen reader dismisses it                                                                                                                                             | `Dismissed` with the notice's id, once, when it sends it away                                                                                                                                                                                                                      |
| Always true      | It lies over the page and what floats there, and [under what opens](#under-what-opens). It takes only the touches on its box, and Back never closes it. It rests a `spacing.edge` above what floats, and the page ends above it                                                                 | The notice moves with it from the touch slop on. A slide taps nothing. The time stands still until the last finger is gone, and then starts anew                                                                                                                                   |
| Relies on        | The skin: it rests a notice at the bottom. Compose: `calculateRecommendedTimeoutMillis` knows the phone's setting, and a screen reader says a polite live region by itself when it comes or its words change                                                                                    | Compose: a sample in a layer that moves still tells how far the finger moved. It comes only if something that stands still is under the finger too, which is a box around the page, the notice and the sheet. A finger that the system takes away comes as a lift already consumed |
| How it is proven | `RendererTest`: its time, once for each id and longer where the phone asks for it, the tab bar, the last row and the scroll bar beside it, its button, the place of what opens over it, its time under that, its sides, a tap on its words, the room around them, and a screen reader's dismiss | `RendererTest`: the three ways out, from its button, its words and beside them, far and fast, the way back, up, one thrown back, stopped or lost, and the time under two fingers                                                                                                   |
| How it is judged | By eye: how it comes, and how it looks through the glass of what opens. By hand: what a screen reader says, also when what covered it closes                                                                                                                                                    | By hand: how far and how fast is enough                                                                                                                                                                                                                                            |

The page keeps its place unless it is at its end.

A finger slides every notice away, and no screen asks for it. At the touch slop its direction is settled: down or to a side, whichever the finger has moved more. From there on the notice follows without a jump, and nothing in it hears the finger. What lies in it waits as on a page that scrolls.

| The finger                                                               | The notice                                                      |
| ------------------------------------------------------------------------ | --------------------------------------------------------------- |
| Lifts before the touch slop                                              | It returns. On a button or on words that answer, that was a tap |
| Lifts slowly or after a rest, at least `spacing.touch` from its place    | It is sent away                                                 |
| Lifts as fast as the phone asks of a fling, in the direction it has come | It is sent away, however short the way                          |
| Lifts otherwise, or is taken away by the system                          | It returns                                                      |
| Moves up                                                                 | It stays                                                        |

Once sent away it reports `Dismissed`. When it is no longer described, it goes on in its direction from the speed it has and fades. While it is described, it returns.

### Under what opens

What opens lies over a notice, and nothing moves for it. The notice stays at its place there, or comes to it, and is covered as the page is: no finger reaches it, and it is not read.

Its time stands still meanwhile, for nobody can answer it. It goes on when the last thing that is open begins to close, because from then on a finger and a screen reader reach the notice again.

## A menu

| Contract line    | A menu                                                                                                                                                                                                                                                                                                                                                                                                                                |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show the items of an action, or the options of a choice                                                                                                                                                                                                                                                                                                                                                                               |
| Given            | An `Action` with a [`menu`](ui_spec.md#purpose), and its place in its group. Or a `Choice`                                                                                                                                                                                                                                                                                                                                            |
| Can be           | Closed, open, or open under one submenu                                                                                                                                                                                                                                                                                                                                                                                               |
| Reports          | `Tapped` of the chosen item, or `Chosen` with the place of another option, and nothing else (P3.1)                                                                                                                                                                                                                                                                                                                                    |
| Always true      | It opens when a finger lifts from its owner, and a chosen item closes it. At most one is open. Its owner is on a described screen that nothing covers. It lies inside the safe area, and the edges it hangs from stay where they were when it opened                                                                                                                                                                                  |
| Relies on        | Ids that are used once                                                                                                                                                                                                                                                                                                                                                                                                                |
| How it is proven | [`MenuTest`](../ui_renderer/src/test/kotlin/io/github/anastaci1a/localica/ui/renderer/MenuTest.kt): owner, place, edge. `RendererTest`: what the app hears, the way back, what interrupts a flight, a menu from a bar, row and sheet, places, new items, touches, columns, width, a submenu, its title, the ways back, a choice, two owners, a hidden owner, a button that comes back, a second tap, one that flew, and 50,000 owners |
| How it is judged | By hand: a menu at each edge of the window. By eye: how a submenu comes out of its item and goes back                                                                                                                                                                                                                                                                                                                                 |

Beside its owner it rests below it if the owner's middle is at or above that of its room, else above. It lies `spacing.menu.beside` from it, in a room `spacing.menu.edge` from the safe area above and below and `spacing.edge` at the sides.

If the owner is narrower than the window and in its middle, within 1 dp, the menu has the same middle. Else it lies at the side of its room where the owner is, and for an owner as wide as the window at the left, or at the start if `spacing.menu.mirrored`.

The menu of a button keeps to the button's own edge on that side instead, as near as its room allows.

It never goes to the other side. Where its own is too low for all items, it ends with its room and scrolls. Only where not even one item fits there, it lies over its owner.

Over its owner it covers the whole box and grows toward the middle of the window. In the upper half the top edges are the same, else the bottom ones, and at the right the right edges, else the left ones. It is as near to that as its room allows.

The two edges it hangs from are chosen once, when it opens, and stay where they are then. New items change its size from there, in one that has the middle of its owner to both sides, and what does not fit beyond an edge scrolls. Only a smaller safe area moves it, as far as it must.

The owner of a choice's menu is the value with its arrows and the [room around them](ui_skin.md#purpose), though the whole row opens it. A long value takes half of the row at most, so the label keeps the rest.

Its rows share three columns: the check mark of the chosen option, icons and words. One that no row needs takes no room. An item that has a menu of its own ends with an arrow, and the words of the others take that room too.

All are `spacing.menu.gap` apart, and lie [the room](#the-room-inside) from the edge. The column of the icons is `spacing.icon` wide, and the marks are as wide as `spacing.menu` says, times `spacing.grown`. A larger mark reaches over both sides evenly, but for a check mark that the skin puts past the middle.

The items touch each other, so a finger between two of them always finds one, however low they are.

A menu is short, so all its rows are built at once, and the widest is known. A long menu is as tall as the window and the skin allow and scrolls inside. That of a choice starts with the chosen option in the middle. A label too long for the width goes on in the next line.

An item with a menu of its own opens that submenu over the menu, as a second thing whose source is the item. The menu stays behind it, as the skin draws one that is [`covered`](ui_skin.md#purpose).

The first row of a submenu is its title: the item again, with the mark `back` in the place of its arrow. At the closed end the title lies on the item, and both have the same words, so the item seems to become it.

If the surface hides what it grows out of, the title stands for the item (`stacked`). It is whole in every frame, and the item is gone from the first until the submenu is. It stays at the top while the other rows scroll below it. Only if the menu closes too does it fade, as an item would.

A submenu starts at the side of its menu. Its top is `spacing.menu.step` above the item, but at least as far below the top of the menu. If the menu opened upward, the submenu ends that far above its lower end instead. Where the window has no room for it, it moves as far as it must.

| This happens under a submenu                                                 | What closes              |
| ---------------------------------------------------------------------------- | ------------------------ |
| A tap on its title or on the menu behind, Back, or a screen reader's dismiss | The submenu              |
| A tap beside both, or on an item that leads nowhere further                  | The submenu and its menu |

A screen reader does not reach the menu behind. It reads the title first, and says what a tap on it does with the word that the app gives the [renderer](ui_renderer.md#usage). It calls an item that leads into a submenu collapsed.

It reads a choice as a list to open, with its label and its value, and says which option is chosen.

Each owner's menu is a thing of its own. One can therefore close into its row while the menu of another row opens. It closes in the skin it opened in, also when another skin was chosen in it.

The surface of a menu says whether what it grows out of is drawn meanwhile (`hidesSource`). By default it is. Else that fades out while the menu comes, and in while it closes or turns round, with the skin's `motion`. It is whole when the menu is gone, with its new value after a choice.

A menu grows out of a button or the value of a choice. A submenu grows out of its item, which does not fade but [goes at once](#a-menu). The menu of any other row lies beside that, so the row does not fade.

The menu of a button in a `Toolbar` takes that along instead, and that of a choice its value, if its surface hides it. Then the skin gets a [`Source`](ui_skin.md#purpose), and says from when to when it draws the button or the value. If icons share a surface, that and all on it are the button.

The menu of a row takes the row, with its piece of the block and its line, and [lifts it](glass_flight.md#the-menu-of-a-row). Where it rests over the row, the page still draws that.

The `Source` is made with the menu and ends with it. So what it took is back whatever else changes, such as the page, the skin or the tone. Where the skin does not take it, it fades.

Only the drawing goes, with the glass or the fill that is the owner's own. A surface that the owner of a fading menu shares with others, its block and the line below it stay. It keeps its place, its size, its touches and what a screen reader finds.

The owner is looked for at its last place, and from there up to 200 places away. That is as far as a list in Compose looks for a row by its id, so a long list is not built for it.

## Touches

For a touch a box is the one it has at that moment, or that at rest for a menu that takes its source along (P6.3). The veil belongs to what lies below, but takes its touches while the thing is open. That of a menu does the same, and is unseen but for that of a row.

| The finger lands | While it opens or is open                                                                            | While it closes                                                        |
| ---------------- | ---------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------- |
| On its box       | Its controls answer, those of a dialog once it stands (P6.8)                                         | Nothing happens, also not below it. Of a menu, what lies below gets it |
| Beside it        | A tap reports `Dismissed`, or closes the menu unheard. A drag does nothing. Nothing below is reached | What lies below gets it                                                |

A menu that closes is no obstacle from its first frame on: a tap, a press with its look, a drag and a scroll go to the page, or to the menu that a submenu closes over. So a tap on its button opens it again, and from then on it takes its touches.

Until then nothing in it takes a finger, and its glass lets go of the one it had. To share the touches would not do: Compose would end a drag on the page with the menu. A screen reader finds the same under a finger.

Where a menu lies over the source it takes along, a tap on that closes it for the first half of its way out, as one beside it does.

A skin can let a finger [slide](ui_skin.md#purpose) among the final actions of a sheet or a dialog, or the items of a menu (P6.1). Here all of these are actions. The finger can also start on words, or where there is nothing:

- The action it is on is pressed, and the lift does that one. Off all of them the lift does nothing.
- The next action is pressed before the last one is let go.
- The finger feels a tick at each new one, as far as the phone's setting for touch feedback lets it.
- The one it starts on never ticks. If it starts on none, the skin says whether the first one does.
- It is pressed at once, or after the `rest` of the skin, also where the actions scroll. A lift before that does it too.
- A scroll takes the finger, and then nothing is pressed or done. In a menu the skin can hold a finger that has rested for a way.
- A menu does the action at once. That stays pressed as long as the skin says, but one with a material of its own is let go.
- The title of a submenu is such an action, and leads back. One that is switched off is not.
- A control, a row or a button of the content keeps a finger that starts on it, and no slide chooses it.

A finger that is down in a thing when it begins to close does nothing more. A control it held returns and reports nothing.

The finger that opens a menu has lifted by then, however long it was down. It can therefore not choose an item in the same touch.

Two limits are known. A box smaller than 48 dp on its way also takes a touch close beside it, as every small control does in Compose. A finger that was already down on the page, on a notice or in the sheet when something opened still counts there.

## What happens meanwhile

| This happens                                         | To a sheet or a dialog                                                              |
| ---------------------------------------------------- | ----------------------------------------------------------------------------------- |
| It is no longer described while it opens             | It turns round where it is, with the speed it has                                   |
| It is described again while it closes                | It turns round the same way and answers again                                       |
| Another screen is described in its place             | The content is new at once and at its own top. The size travels, and nothing closes |
| A sheet with a dialog over it is no longer described | Both close at once                                                                  |
| The phone is turned                                  | It is shown at rest                                                                 |

The renderer alone holds which menu is open and at which submenu, and the app hears of none of this:

| This happens                                                          | To an open menu                                                                                                                                                          |
| --------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Its owner is described anew                                           | It shows the items now described, and its size travels from the edges it hangs from. It closes if there are none. A submenu that is gone closes                          |
| Its owner goes, moves to another group, or moves more than 200 places | It closes to where its owner was, or into it if that is still in view                                                                                                    |
| The page scrolls, as by a finger that was already down                | It stays where it opened. It closes into its owner where that is then                                                                                                    |
| Its owner moves while it opens or closes                              | The closed end follows it in every frame                                                                                                                                 |
| Its owner leaves the view while it opens or closes                    | The closed end stays where it was until the travel ends                                                                                                                  |
| Its owner lies under a bar                                            | It counts as in view. The menu travels over the bar                                                                                                                      |
| Its owner was out of view before it begins to close                   | It fades where it is, or [closes in its own middle](glass_flight.md#the-rule) if it takes its source along. From a fixed spot it also goes toward the edge it rests near |
| A sheet or a dialog is described, or another tab or page              | It closes, below the sheet or the dialog, and over the page                                                                                                              |
| The sheet it was opened in closes                                     | It closes with it                                                                                                                                                        |
| Its owner is tapped while it closes                                   | It turns round where it is                                                                                                                                               |
| Another owner is tapped while it closes                               | It goes on closing, and the other menu opens                                                                                                                             |
| The phone is turned                                                   | It is forgotten                                                                                                                                                          |
| A notice comes or goes                                                | It stays open where it is                                                                                                                                                |

The app describes a notice and takes it away. The renderer holds only its clock and how far a finger has it:

| This happens                                     | To a notice                                                                                                                                                  |
| ------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| It is described anew, also with other words      | It stays, and its time runs on                                                                                                                               |
| It is tapped, its time is up, or it is sent away | The app hears it. The notice stays until it is no longer described                                                                                           |
| It is no longer described under a finger         | It closes from where it is, and the finger does nothing more                                                                                                 |
| It is tapped while it closes                     | Nothing happens, also not below it                                                                                                                           |
| Another is described in its place                | The content is new at once, the size travels, and the time of the new one starts. A finger keeps it, and one that was sent away returns with the new content |
| The tab or the screen changes                    | It stays, and its time runs on                                                                                                                               |
| A sheet, a dialog or a menu opens or closes      | It stays at its place, and its time [stands still](#under-what-opens) while one is open                                                                      |
| The app is in the background                     | Its time runs on                                                                                                                                             |
| The phone is turned                              | It is shown at rest, and its time starts anew                                                                                                                |
