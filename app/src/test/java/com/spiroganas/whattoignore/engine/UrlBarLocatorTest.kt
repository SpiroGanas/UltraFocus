package com.spiroganas.whattoignore.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlBarLocatorTest {
    private data class Node(
        override val text: CharSequence? = null,
        override val viewId: String? = null,
        override val className: CharSequence? = "android.widget.FrameLayout",
        override val isFocused: Boolean = false,
        override val isEditable: Boolean = false,
        val children: List<Node> = emptyList(),
    ) : ScreenNode {
        override val childCount: Int get() = children.size

        override fun child(index: Int): ScreenNode? = children.getOrNull(index)
    }

    private fun tree(vararg children: Node) = Node(children = children.toList())

    @Test
    fun `finds an editable field holding a web address`() {
        val root = tree(Node(text = "Menu"), tree(Node(text = "reddit.com/r/all", isEditable = true)))
        assertEquals(UrlBarReading("reddit.com/r/all", focused = false), UrlBarLocator.findByHeuristic(root))
    }

    @Test
    fun `finds a text view whose ID mentions url`() {
        val root = tree(Node(text = "https://example.com", viewId = "browser:id/toolbar_url", isFocused = true))
        assertEquals(UrlBarReading("https://example.com", focused = true), UrlBarLocator.findByHeuristic(root))
    }

    @Test
    fun `ignores page content and plain labels`() {
        val page =
            Node(className = "android.webkit.WebView", children = listOf(Node(text = "reddit.com", isEditable = true)))
        val root = tree(Node(text = "reddit.com"), page, Node(text = "search words", isEditable = true))
        assertNull(UrlBarLocator.findByHeuristic(root))
    }

    @Test
    fun `stops after a bounded number of nodes`() {
        val filler = List(UrlBarLocator.MAX_NODES) { Node(text = "item $it") }
        val root = tree(*filler.toTypedArray(), Node(text = "reddit.com", isEditable = true))
        assertNull(UrlBarLocator.findByHeuristic(root))
    }
}
