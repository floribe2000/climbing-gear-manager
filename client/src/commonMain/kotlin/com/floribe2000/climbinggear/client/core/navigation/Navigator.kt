package com.floribe2000.climbinggear.client.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Polymorphic
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule

/** An open page. The [number] tells apart pages with the same [route], so that each has a state of its own. */
@Serializable
data class Page(
    val route: @Polymorphic NavKey,
    val number: Long,
)

/**
 * The open pages.
 *
 * @property pages from the start page to the visible one, never empty
 * @property left main pages that the user has left for another one. They keep their state until they are shown again.
 */
class Navigator internal constructor(
    private val pages: SnapshotStateList<Page>,
    private val left: SnapshotStateList<Page>,
) {
    private val start = pages.first().route::class
    private var lastNumber = (pages + left).maxOf { it.number }

    val current: NavKey get() = pages.last().route
    val routes: List<NavKey> get() = pages.map { it.route }

    private fun newPage(route: NavKey) = Page(route, ++lastNumber)

    fun open(route: NavKey) {
        pages += newPage(route)
    }

    fun back() {
        if (pages.size > 1) pages.removeAt(pages.lastIndex)
    }

    /** Closes the topmost page of this kind and all above. Does nothing if there is none, for example after two clicks. */
    inline fun <reified T : NavKey> close() = closeDownTo(inclusive = true) { it is T }

    inline fun <reified T : NavKey> returnTo() = closeDownTo(inclusive = false) { it is T }

    /** Opens [route] in place of the topmost page of this kind. */
    inline fun <reified T : NavKey> replace(route: NavKey) = replace(route) { it is T }

    @PublishedApi
    internal fun replace(
        route: NavKey,
        isMeant: (NavKey) -> Boolean,
    ) = Snapshot.withMutableSnapshot {
        val index = pages.indexOfLast { isMeant(it.route) }
        if (index >= 0) pages.removeRange(index, pages.size)
        open(route)
    }

    @PublishedApi
    internal fun closeDownTo(
        inclusive: Boolean,
        isMeant: (NavKey) -> Boolean,
    ): Boolean {
        val index = pages.indexOfLast { isMeant(it.route) }
        val keep = if (inclusive) index else index + 1
        if (index < 0 || keep == 0) return false
        pages.removeRange(keep, pages.size)
        return true
    }

    /**
     * Shows a main page directly above the start page.
     *
     * @param asLeft whether it looks the way the user left it
     */
    fun showMainPage(
        route: NavKey,
        asLeft: Boolean = true,
    ) = Snapshot.withMutableSnapshot {
        returnToStart()
        val before = left.find { it.route == route }
        left.remove(before)
        if (route::class != start) pages += before.takeIf { asLeft } ?: newPage(route)
    }

    /** The page above stays the way it is for [showMainPage]. */
    fun returnToStart() =
        Snapshot.withMutableSnapshot {
            val index = pages.indexOfLast { it.route::class == start }
            left += pages.drop(index + 1)
            pages.removeRange(index + 1, pages.size)
        }

    /** Shows exactly these pages. Those that are open already keep their state. */
    fun restore(routes: List<NavKey>) =
        Snapshot.withMutableSnapshot {
            val common = pages.zip(routes).takeWhile { (page, route) -> page.route == route }.size
            pages.removeRange(common, pages.size)
            routes.drop(common).forEach { route ->
                val before = left.find { it.route == route }
                left.remove(before)
                pages += before ?: newPage(route)
            }
        }

    /** What to draw for the open pages. */
    @Composable
    fun entries(provider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<Page>> {
        val entries =
            rememberDecoratedNavEntries(
                backStack = left + pages,
                entryDecorators =
                    listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            ) { page ->
                val entry = provider(page.route)
                NavEntry(page, contentKey = page.number) { entry.Content() }
            }
        return entries.takeLast(pages.size)
    }
}

/** @param routes knows all routes, so that the open pages survive the end of the process */
@Composable
fun rememberNavigator(
    start: NavKey,
    routes: SerializersModule,
): Navigator {
    val configuration = remember(routes) { SavedStateConfiguration { serializersModule = routes } }
    val serializer = remember { SnapshotStateListSerializer(Page.serializer()) }
    val pages =
        rememberSerializable(serializer = serializer, configuration = configuration) {
            listOf(Page(start, 0)).toMutableStateList()
        }
    val left = rememberSerializable(serializer = serializer, configuration = configuration) { SnapshotStateList() }
    return remember(pages, left) { Navigator(pages, left) }
}
