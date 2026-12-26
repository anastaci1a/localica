package io.github.anastaci1a.localica.ui.components

import androidx.compose.ui.geometry.Rect

/** Content identity only. Shared components alone map a role to motion and rendering policy.
 * Type parameters carry existing shared contact/preparation data without a dependency on a screen. */
sealed interface TriggerRole<out Contact, out Preparation> {
    data object Surface : TriggerRole<Nothing, Nothing>
    data object PlainIcon : TriggerRole<Nothing, Nothing>
    data object Contextual : TriggerRole<Nothing, Nothing>
    data object Navigation : TriggerRole<Nothing, Nothing>
    data object BrowseOptions : TriggerRole<Nothing, Nothing>
    /** One body growing from itself: from its smaller self at [anchor], or else from its own centre. */
    data class Itself(val anchor: Rect? = null) : TriggerRole<Nothing, Nothing>
    data object Lyrics : TriggerRole<Nothing, Nothing>
    data class SelectionItem<Entry>(val entry: Entry) : TriggerRole<Entry, Nothing>
    data class MaterialSurface<Plane>(val plane: Plane) : TriggerRole<Plane, Nothing>
    data class RetainedSurface<Plane>(val plane: Plane) : TriggerRole<Plane, Nothing>
    data class LyricsHeader<Contact, Preparation>(val contacts: Contact, val preparation: Preparation, val separated: Boolean,
        val side: Float = -1f) : TriggerRole<Contact, Preparation>
}
