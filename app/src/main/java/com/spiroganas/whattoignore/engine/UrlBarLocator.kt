package com.spiroganas.whattoignore.engine

import com.spiroganas.whattoignore.core.UrlBarParser

/** The text of a browser address bar and whether the user is editing it. */
data class UrlBarReading(
    val text: String,
    val focused: Boolean,
)

/**
 * The parts of an accessibility node the address-bar search needs, so the
 * search can be tested on the JVM.
 */
interface ScreenNode {
    val viewId: String?
    val text: CharSequence?
    val className: CharSequence?
    val isFocused: Boolean
    val isEditable: Boolean
    val childCount: Int

    fun child(index: Int): ScreenNode?
}

/**
 * Fallback for when a supported browser's address bar is not found by its
 * view ID (usually because a browser update renamed it): a bounded
 * breadth-first search for an editable field, or a view whose ID mentions
 * "url", whose text parses as a web address. Web content is skipped, so text
 * on a page can never cause a block.
 */
object UrlBarLocator {
    /** Upper bound on nodes visited, to keep event handling cheap. */
    const val MAX_NODES = 250

    private const val WEB_VIEW = "android.webkit.WebView"

    fun findByHeuristic(root: ScreenNode): UrlBarReading? {
        val queue = ArrayDeque<ScreenNode>()
        queue.addLast(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (node.className?.toString() == WEB_VIEW) continue
            if (looksLikeUrlBar(node)) return UrlBarReading(node.text.toString(), node.isFocused)
            for (i in 0 until node.childCount) {
                node.child(i)?.let(queue::addLast)
            }
        }
        return null
    }

    private fun looksLikeUrlBar(node: ScreenNode): Boolean {
        val text = node.text?.toString() ?: return false
        val urlField = node.isEditable || node.viewId?.contains("url", ignoreCase = true) == true
        return urlField && UrlBarParser.parse(text) != null
    }
}
