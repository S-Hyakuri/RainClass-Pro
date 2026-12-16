package com.rainclass.pro.ui

import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.SlideItem

/** Never apply a bookmark to another account, deck revision or missing page. */
data class ReadingPosition(val owner: String, val revision: String, val page: Int) {
    fun matches(scope: String, deck: CoursewareDeck) =
        owner == scope && revision == deck.readingRevision()

    fun restore(scope: String, deck: CoursewareDeck, slides: List<SlideItem>): Int =
        if (matches(scope, deck) && slides.any { it.pageIndex == page }) page
        else slides.firstOrNull()?.pageIndex ?: 1
}

internal val RainClassUiState.readingOwner: String
    get() = if (isLiveAccountMode) "account:${activeAccount?.accountId}" else "demo"

internal fun CoursewareDeck.readingRevision(): String =
    listOf(id, courseId, remoteCardId, source.name, createdAtMs.toString(), title)
        .joinToString("") { "${it.length}:$it" }
