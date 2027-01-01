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
import com.floribe2000.climbinggear.core.Ids
import kotlinx.serialization.Polymorphic
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule

/**
 * An open page.
 *
 * @property id gives each page a state of its own, also if the same [route] is open twice. It is random, because the
 * view models of a closed window can stay in memory, and a page of the next window must not get them.
 */
@Serializable
data class Page(
    val route: @Polymorphic NavKey,
    val id: String = Ids.new(),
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

    val current: NavKey get() = pages.last().route
    val routes: List<NavKey> get() = pages.map { it.route }

    fun open(route: NavKey) {
        pages += Page(route)
    }

    fun back() {
        if (pages.size > 1) pages.removeAt(pages.lastIndex)
    }

    /** Closes the topmost page of this kind and all above. Does nothing if there is none, as after a second click. */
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
        if (asLeft) leaveMainPage() else closeDownTo(inclusive = false) { it::class == start }
        if (route::class != start) {
            val before = takeLeft(route)
            pages += before.takeIf { asLeft } ?: Page(route)
        }
    }

    /** Returns to the start page. Call it only on a main page, which then stays the way it is for [showMainPage]. */
    fun leaveMainPage() =
        Snapshot.withMutableSnapshot {
            val page = pages.last()
            if (page.route::class != start) {
                left.removeAll { it.route == page.route }
                left += page
                closeDownTo(inclusive = false) { it::class == start }
            }
        }

    /**
     * Shows exactly these pages. Those that are open already keep their state.
     *
     * @param routes the first one has to be a start page
     */
    fun restore(routes: List<NavKey>) =
        Snapshot.withMutableSnapshot {
            val common = pages.zip(routes).takeWhile { (page, route) -> page.route == route }.size
            pages.removeRange(common, pages.size)
            routes.drop(common).forEach { pages += takeLeft(it) ?: Page(it) }
        }

    private fun takeLeft(route: NavKey) = left.find { it.route == route }?.also { left -= it }

    /**
     * What to draw for the open pages.
     *
     * @param provider is not asked again when values change that it uses, so its pages have to read them by themselves
     */
    @Composable
    fun entries(provider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<Page>> {
        val entries =
            rememberDecoratedNavEntries(
                backStack = left + pages,
                entryDecorators =
                    listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            ) { page ->
                val entry = provider(page.route)
                NavEntry(page, contentKey = page.id, metadata = entry.metadata) { entry.Content() }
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
            listOf(Page(start)).toMutableStateList()
        }
    val left = rememberSerializable(serializer = serializer, configuration = configuration) { SnapshotStateList() }
    return remember(pages, left) { Navigator(pages, left) }
}
