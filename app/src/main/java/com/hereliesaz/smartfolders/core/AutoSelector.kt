package com.hereliesaz.smartfolders.core

/**
 * Suggests apps to add to a folder from its current contents.
 * Score = category match (2) + shared label token (1 each, max 2). Threshold keeps noise out.
 */
object AutoSelector {
    fun suggest(current: List<AppInfo>, candidates: List<AppInfo>, limit: Int = 12, threshold: Int = 2): List<AppInfo> {
        if (current.isEmpty()) return emptyList()
        val have = current.map { it.packageName }.toSet()
        val cats = current.map { it.category }.filter { it != AppCategory.OTHER }.toSet()
        val tokens = current.flatMap { tokens(it.label) }.toSet()
        return candidates.asSequence()
            .filter { it.packageName !in have }
            .map { it to score(it, cats, tokens) }
            .filter { it.second >= threshold }
            .sortedWith(compareByDescending<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() })
            .map { it.first }.take(limit).toList()
    }

    private fun score(app: AppInfo, cats: Set<AppCategory>, tokens: Set<String>): Int =
        (if (app.category in cats) 2 else 0) + minOf(2, tokens(app.label).count { it in tokens })

    private fun tokens(label: String): Set<String> =
        label.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
}
