# The parts of the renderer and of the glass

The [renderer](ui_renderer.md) is one module of fifteen parts, and the [glass skin](skin_glass.md) one of nineteen. A part uses exactly the parts in its row, and all of them stand above it, so there is no circle. [`PartsTest`](../ui_renderer/src/test/kotlin/io/github/anastaci1a/localica/ui/renderer/PartsTest.kt) holds the compiled code to these tables. Another use needs the same approval as a dependency in `.hull/map.toml`.

The test does not see what the compiler copies or drops, such as a constant, an inline function or a type alias, nor a tool that no row names.

The tools of Android and Compose stand first. A part whose row names none says which piece is used, where and how far, and never how it is drawn. A piece is made once two places need it.

| Part    | Files                                                                                                                               | Its one job                               | Uses    |
| ------- | ----------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------- | ------- |
| Blends  | `BlendMode`                                                                                                                         | Mixes a color with what is there          | nothing |
| Layers  | `GraphicsLayer`, `GraphicsLayerKt`, `GraphicsLayerScope`, `GraphicsLayerScopeKt`, `GraphicsLayerModifierKt`, `RenderNode`, `Canvas` | Records what is drawn, or draws it as one | nothing |
| Shaders | `RuntimeShader`, `RenderEffect`, `RenderEffectKt`                                                                                   | Bends, blurs and lights                   | nothing |

## The renderer

| Part       | Files                                               | Its one job                                                                                                       | Uses                                                                    |
| ---------- | --------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------- |
| Fingers    | `Roam.kt`, `Sideways.kt`, `Slide.kt`                | Reads what one finger does and tells its caller what it meant                                                     | nothing                                                                 |
| Past       | `Past.kt`                                           | Takes what scrolls past its end, and brings it back                                                               | Fingers                                                                 |
| Pictures   | `Arrival.kt`, `Pictures.kt`                         | Keeps the pictures of the app up to a bound, shows one in a place that never waits for it, and lets a page appear | Layers                                                                  |
| Stage      | `Stage.kt`                                          | Is what every part that draws is given, with the ways to draw from it                                             | Fingers, Layers, Pictures                                               |
| Controls   | `Control.kt`                                        | Shows a switch or a slider and moves its thumb                                                                    | Fingers, Stage                                                          |
| Elements   | `Elements.kt`, `Choice.kt`, `Pieces.kt`, `Strip.kt` | Shows one element, or those of a toolbar or a tab bar side by side, or the room for them                          | Controls, Fingers, Pictures, Stage                                      |
| Page       | `Page.kt`                                           | Lays the groups of a screen out as rows or tiles that scroll                                                      | Elements, Fingers, Past, Pictures, Stage                                |
| Scroll bar | `ScrollBar.kt`, `Trail.kt`                          | Shows where a page is and lets a finger move it                                                                   | Fingers, Layers, Past, Stage                                            |
| Opening    | `Opening.kt`                                        | Brings one screen in and out again, and is given how it lies and its inside                                       | Fingers, Layers, Stage                                                  |
| Bars       | `Front.kt`, `Header.kt`, `Leaves.kt`                | Shows the header and what floats at an edge of the window, and its buttons over the pages                         | Elements, Opening, Past, Stage                                          |
| Chain      | `Chain.kt`, `Whole.kt`                              | Shows a page with its header, moves one page over another below the buttons in front, and answers Back            | Bars, Elements, Opening, Page, Past, Scroll bar, Stage                  |
| Things     | `Thing.kt`, `Notice.kt`                             | Lays out a sheet, a dialog and a notice, and times that                                                           | Bars, Elements, Fingers, Layers, Opening, Page, Past, Scroll bar, Stage |
| Menus      | `MenuOpen.kt`                                       | Says what the open menu shows and hears, opens it and lays it out                                                 | Elements, Fingers, Opening, Past, Scroll bar, Stage                     |
| Tabs       | `Tabs.kt`                                           | Shows the chosen tab and the one that gives way to it, above the tab bar and what floats on every tab             | Bars, Chain, Elements, Layers, Opening, Stage                           |
| Renderer   | `Renderer.kt`                                       | Lays the parts over each other and keeps what they share                                                          | Bars, Chain, Layers, Menus, Opening, Pictures, Stage, Tabs, Things      |

A part tells one that stands below it through a function it is given, as a tap tells `Renderer` that a menu is wanted.

Renderer makes what parts share, and one part writes each piece: Controls a value under a finger, Elements the places and the icons, Opening how a source fades, Menus what one takes along, Renderer the open menu. The app makes the pictures, each page its own arrival, and Scroll bar says whether the page passes.

Nearly every part hands the stage on to Elements or Controls, which read nearly all of it, so it stays one.

In the stage the values, the places, the fades, the sources and the icons are private, and one function writes each. The compiler does not check which part calls it, or what a part does with a map it made itself.

## The glass skin

| Part    | Files                              | Its one job                                                                                                                   | Uses                                                                                            |
| ------- | ---------------------------------- | ----------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------- |
| Meter   | `Meter.kt`                         | Measures how bright strips of the page are                                                                                    | Layers                                                                                          |
| Touch   | `Touch.kt`                         | Has the springs, the blur and the colors of iOS, says what is glass, and what a finger does to it                             | nothing                                                                                         |
| Scatter | `Scatter.kt`                       | Ends every program and every soft gradient, so that none shows steps                                                          | Shaders                                                                                         |
| Blur    | `Blur.kt`                          | Blurs a part of a picture, each pixel by a radius of its own                                                                  | Layers, Scatter, Shaders                                                                        |
| Copies  | `Copies.kt`                        | Blurs what all small glass shows of a page in one picture                                                                     | Blur, Layers, Scatter, Shaders                                                                  |
| Edge    | `Edge.kt`                          | Lets the page end below the bars, and says what tone they have                                                                | Blends, Blur, Layers, Meter, Scatter, Shaders, Touch                                            |
| Traits  | `Traits.kt`                        | Has the numbers of glass by its size, mixed out of two sizes on a flight, and what each look does to the page                 | nothing                                                                                         |
| Corner  | `Corner.kt`                        | Knows the corners of iOS, as the numbers a program is given, and places what is drawn larger                                  | Layers, Traits                                                                                  |
| Presses | `Pressed.kt`                       | Fills or dims what a finger presses                                                                                           | Blends, Edge, Layers, Touch                                                                     |
| Forming | `Forming.kt`                       | Says how far glass has formed, what all that lies on it is then, and how wide a blur of iOS is                                | Layers, Shaders                                                                                 |
| Flight  | `Flight.kt`                        | Says where a menu, its button and what lies on them are on the way between them                                               | Corner, Forming, Layers, Traits                                                                 |
| Glass   | `Glass.kt`, `Lifted.kt`, `Melt.kt` | Draws glass: regular or clear, melting, with its edge light, its shadow, the light of a finger and the row that lies above it | Copies, Corner, Edge, Flight, Forming, Layers, Presses, Scatter, Shaders, Touch, Traits         |
| Lens    | `Lens.kt`                          | Lifts and stretches a lens, and makes one of the thumb of a switch or a slider                                                | Corner, Glass, Layers, Touch, Traits                                                            |
| Mark    | `Mark.kt`                          | Marks the chosen tab, and is a lens over the bar while a finger holds it                                                      | Blends, Glass, Layers, Lens, Touch                                                              |
| Title   | `Title.kt`                         | Blurs the title of a page out and in                                                                                          | Layers, Shaders, Touch                                                                          |
| Alert   | `Alert.kt`                         | Says how an alert lies, comes and goes, and what dims the page below it                                                       | Touch                                                                                           |
| Passing | `Passing.kt`                       | Moves one page over another, with a shadow around it and a veil over the one it covers                                        | Forming, Layers, Scatter                                                                        |
| Bounce  | `Bounce.kt`                        | Says how a page comes back from past its end                                                                                  | nothing                                                                                         |
| Skin    | `GlassSkin.kt`                     | Says which piece is where, and how far it goes                                                                                | Alert, Bounce, Edge, Flight, Forming, Glass, Lens, Mark, Passing, Presses, Title, Touch, Traits |

What a part below draws on a surface, above all that lies on it, it adds to `Surface.marks` as a function.
