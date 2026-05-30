package com.devop.m_feishin.data.lyrics

import java.text.Normalizer

private val nonAlnum = Regex("[^a-z0-9\\s]")
private val whitespace = Regex("\\s+")

internal fun normalize(text: String?): String {
    if (text.isNullOrBlank()) return ""
    val stripped = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
    return stripped.lowercase()
        .replace(nonAlnum, " ")
        .replace(whitespace, " ")
        .trim()
}

internal fun tokens(text: String?): Set<String> {
    val n = normalize(text)
    if (n.isEmpty()) return emptySet()
    return n.split(" ").filter { it.isNotEmpty() }.toSet()
}

/** 0.0 = perfect match, 1.0 = no overlap. Mirrors Feishin's lower-is-better convention. */
internal fun similarityScore(candidate: String?, target: String?): Double {
    val a = normalize(candidate)
    val b = normalize(target)
    if (a.isEmpty() || b.isEmpty()) return 1.0
    if (a == b) return 0.0
    if (a.contains(b) || b.contains(a)) return 0.15
    val ta = a.split(" ").toSet()
    val tb = b.split(" ").toSet()
    val intersection = ta.intersect(tb).size
    val union = ta.union(tb).size
    if (union == 0) return 1.0
    return 1.0 - intersection.toDouble() / union
}

internal fun combinedScore(
    candidate: RemoteLyricSearchResult,
    query: LyricSearchQuery,
): Double {
    val nameScore = similarityScore(candidate.name, query.name)
    val artistScore = if (query.artist.isNullOrBlank()) nameScore
    else similarityScore(candidate.artist, query.artist)
    return maxOf(nameScore, artistScore)
}

internal fun rankResults(
    results: List<RemoteLyricSearchResult>,
    query: LyricSearchQuery,
): List<RemoteLyricSearchResult> {
    return results
        .map { it.copy(score = combinedScore(it, query)) }
        .sortedWith(
            compareByDescending<RemoteLyricSearchResult> { it.isSynced == true }
                .thenBy { it.score },
        )
}
