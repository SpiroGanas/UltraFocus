package com.spiroganas.whattoignore.ui.picker

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.data.AppChoice
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.system.InstalledApp
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.FakeInstalledApps
import com.spiroganas.whattoignore.testutil.MainDispatcherRule
import com.spiroganas.whattoignore.testutil.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppPickerViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val clock = FakeClock()
    private val installed =
        listOf(
            InstalledApp("com.game", "Game"),
            InstalledApp("com.chat", "Chat"),
            InstalledApp("com.launcher", "Launcher"),
            InstalledApp("com.already", "Already"),
            InstalledApp("com.pending", "Pending"),
        )
    private lateinit var database: AppDatabase
    private lateinit var blockList: BlockListRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        blockList = BlockListRepository(database, clock)
    }

    @After
    fun tearDown() = database.close()

    private fun viewModel() =
        AppPickerViewModel(
            FakeInstalledApps(installed, never = setOf("com.launcher")),
            blockList,
            clock,
            mainDispatcher.dispatcher,
        )

    @Test
    fun `offers apps that are not excluded or already blocked, including ones pending removal`() =
        runTest {
            blockList.addApps(listOf(AppChoice("com.already", "Already"), AppChoice("com.pending", "Pending")))
            blockList.requestAppRemoval("com.pending")
            val state = viewModel().uiState.first { !it.loading }
            assertEquals(listOf("Chat", "Game", "Pending"), state.apps.map { it.label })
        }

    @Test
    fun `search, select and confirm`() =
        runTest {
            val vm = viewModel()
            vm.uiState.first { !it.loading }
            vm.setQuery("ga")
            assertEquals(
                listOf("Game"),
                vm.uiState
                    .first { it.query == "ga" }
                    .apps
                    .map { it.label },
            )
            vm.toggle("com.game")
            vm.toggle("com.chat")
            vm.toggle("com.chat")
            assertEquals(setOf("com.game"), vm.uiState.first { it.selected == setOf("com.game") }.selected)
            vm.confirm()
            vm.uiState.first { it.done }
            assertEquals(listOf("com.game"), blockList.apps.first().map { it.packageName })
        }

    @Test
    fun `filter matches label or package and sorts by label`() {
        val apps = listOf(InstalledApp("org.b", "beta"), InstalledApp("org.a", "Alpha"), InstalledApp("x.y", "Zed"))
        assertEquals(listOf("Alpha", "beta", "Zed"), pickableApps(apps, emptySet(), emptySet(), "").map { it.label })
        assertEquals(listOf("Alpha", "beta"), pickableApps(apps, emptySet(), emptySet(), " ORG ").map { it.label })
        assertEquals(listOf("beta"), pickableApps(apps, setOf("org.a"), setOf("x.y"), "").map { it.label })
    }
}
