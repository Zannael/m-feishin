package com.devop.m_feishin.player

/**
 * Up Next ordering rules, ported from Feishin's player.store.ts (`syncUpNext` / `regroupUpNext`).
 * Pure functions over queue uniqueIds so they apply equally to the queue order and the shuffled
 * play order.
 */

/**
 * The Up Next block stays put only while it is contiguous and sits in front of the current song
 * (queue items pinned between them are allowed). Otherwise — e.g. a song at or below the block
 * was played — the block moves directly after the current song, so Up Next keeps playing next.
 */
internal fun settleUpNext(ids: List<String>, currentId: String?, upNext: List<String>): List<String> {
    if (upNext.isEmpty()) return ids

    val start = ids.indexOf(upNext[0])
    val contiguous = start != -1 && upNext.indices.all { ids.getOrNull(start + it) == upNext[it] }
    val currentIndex = currentId?.let { ids.indexOf(it) } ?: -1
    if (contiguous && start > currentIndex) return ids

    val upNextSet = upNext.toHashSet()
    val rest = ids.filter { it !in upNextSet }
    val at = if (currentId == null) 0 else rest.indexOf(currentId) + 1
    return rest.subList(0, at) + upNext + rest.subList(at, rest.size)
}

/**
 * After songs are moved in the queue: Up Next songs moved out of the section become normal queue
 * items, and moved songs dropped inside it (directly after the current song, or after another
 * Up Next song) join it. Returns the new Up Next ids in queue order.
 */
internal fun regroupUpNext(
    ids: List<String>,
    currentId: String?,
    upNext: List<String>,
    moved: Set<String>,
): List<String> {
    if (upNext.isEmpty()) return upNext

    val kept = upNext.filterTo(LinkedHashSet()) { it !in moved }
    // Queue items pinned between the current song and the block keep the Up Next run going.
    val lastKeptIndex = kept.maxOfOrNull { ids.indexOf(it) } ?: -1

    val result = mutableListOf<String>()
    var previousIsUpNext = false
    ids.forEachIndexed { index, id ->
        when {
            id == currentId -> previousIsUpNext = true
            id in kept -> {
                previousIsUpNext = true
                result += id
            }
            id in moved -> if (previousIsUpNext) result += id
            else -> previousIsUpNext = previousIsUpNext && index < lastKeptIndex
        }
    }
    return result
}
