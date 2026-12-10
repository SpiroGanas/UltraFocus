package com.spiroganas.whattoignore.engine

/**
 * How to read the address bar of one supported browser. The view IDs are
 * starting points and must be re-verified against each browser release.
 */
data class BrowserAdapter(
    val name: String,
    val packages: List<String>,
    val urlBarViewId: String,
)

/** The supported browsers (project plan, section 3.4). */
object BrowserRegistry {
    val adapters: List<BrowserAdapter> =
        listOf(
            BrowserAdapter(
                "Chrome",
                listOf("com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary"),
                "url_bar",
            ),
            BrowserAdapter("Microsoft Edge", listOf("com.microsoft.emmx"), "url_bar"),
            BrowserAdapter("Brave", listOf("com.brave.browser"), "url_bar"),
            BrowserAdapter("Vivaldi", listOf("com.vivaldi.browser"), "url_bar"),
            BrowserAdapter("Firefox", listOf("org.mozilla.firefox"), "mozac_browser_toolbar_url_view"),
            BrowserAdapter("Firefox Focus", listOf("org.mozilla.focus"), "mozac_browser_toolbar_url_view"),
            BrowserAdapter("Samsung Internet", listOf("com.sec.android.app.sbrowser"), "location_bar_edit_text"),
            BrowserAdapter("Opera", listOf("com.opera.browser"), "url_field"),
            BrowserAdapter("Opera Mini", listOf("com.opera.mini.native"), "url_field"),
            BrowserAdapter("DuckDuckGo", listOf("com.duckduckgo.mobile.android"), "omnibarTextInput"),
        )

    private val byPackage: Map<String, BrowserAdapter> =
        adapters.flatMap { adapter -> adapter.packages.map { it to adapter } }.toMap()

    fun adapterFor(packageName: String): BrowserAdapter? = byPackage[packageName]

    fun isSupported(packageName: String): Boolean = packageName in byPackage

    /** Classifies [packageName], given the set of installed apps that can open web links. */
    fun categorize(
        packageName: String,
        browserPackages: Set<String>,
    ): PackageCategory =
        when {
            isSupported(packageName) -> PackageCategory.SUPPORTED_BROWSER
            packageName in browserPackages -> PackageCategory.UNSUPPORTED_BROWSER
            else -> PackageCategory.ORDINARY
        }
}
