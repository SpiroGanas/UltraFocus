package com.spiroganas.whattoignore.ui.picker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.data.AppChoice
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.system.InstalledApp
import com.spiroganas.whattoignore.system.InstalledApps
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Apps the picker offers: launchable, not in [neverBlockable], not already
 * blocked, and matching [query] by label or package name; sorted by label.
 */
fun pickableApps(
    apps: List<InstalledApp>,
    neverBlockable: Set<String>,
    alreadyBlocked: Set<String>,
    query: String,
): List<InstalledApp> {
    val needle = query.trim().lowercase(Locale.ROOT)
    return apps
        .asSequence()
        .filter { it.packageName !in neverBlockable && it.packageName !in alreadyBlocked }
        .filter {
            needle.isEmpty() ||
                it.label.lowercase(Locale.ROOT).contains(needle) ||
                it.packageName.lowercase(Locale.ROOT).contains(needle)
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        .toList()
}

data class AppPickerUiState(
    val loading: Boolean = true,
    val query: String = "",
    val apps: List<InstalledApp> = emptyList(),
    val selected: Set<String> = emptySet(),
    val done: Boolean = false,
)

class AppPickerViewModel(
    private val installedApps: InstalledApps,
    private val blockList: BlockListRepository,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val allApps = MutableStateFlow<List<InstalledApp>?>(null)
    private val excluded = MutableStateFlow<Set<String>>(emptySet())
    private val query = MutableStateFlow("")
    private val selected = MutableStateFlow<Set<String>>(emptySet())
    private val done = MutableStateFlow(false)

    val uiState: StateFlow<AppPickerUiState> =
        combine(allApps, excluded, query, selected, done) { apps, never, text, chosen, finished ->
            AppPickerUiState(
                loading = apps == null,
                query = text,
                apps = pickableApps(apps.orEmpty(), never, emptySet(), text),
                selected = chosen,
                done = finished,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AppPickerUiState())

    init {
        viewModelScope.launch {
            val now = clock.now()
            val blocked =
                blockList.apps
                    .first()
                    .filter { it.toRule().let { rule -> rule.isInForceAt(now) && !rule.isPendingRemovalAt(now) } }
                    .mapTo(HashSet()) { it.packageName }
            val (apps, never) =
                withContext(ioDispatcher) { installedApps.launchableApps() to installedApps.neverBlockable() }
            excluded.value = never + blocked
            allApps.value = apps
        }
    }

    fun setQuery(text: String) {
        query.value = text
    }

    fun toggle(packageName: String) {
        selected.update { if (packageName in it) it - packageName else it + packageName }
    }

    fun confirm() {
        val chosen = selected.value
        val apps = allApps.value.orEmpty().filter { it.packageName in chosen }
        viewModelScope.launch {
            blockList.addApps(apps.map { AppChoice(it.packageName, it.label) })
            done.value = true
        }
    }
}
