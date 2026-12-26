package com.yimi.ledger.ui.voice

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = LedgerApp::class)
class VoiceSessionViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var app: LedgerApp
    private lateinit var store: ViewModelStore
    private var nextItems: List<ParsedTransaction> = emptyList()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        app = ApplicationProvider.getApplicationContext()
        store = ViewModelStore()
        runBlocking {
            app.container.books.ensureReady()
            app.container.repository.replaceAll(emptyList())
        }
    }

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun parseShowsConfirmWithoutPersistingUntilSave() = runBlocking {
        nextItems = listOf(txn(35.0, "午饭"))
        val vm = viewModel()

        vm.parseText("午饭35")

        assertEquals(VoicePhase.CONFIRM, vm.state.value.phase)
        assertEquals(listOf("午饭"), vm.state.value.drafts.map { it.note })
        assertTrue(app.container.repository.getAll().isEmpty())
    }

    @Test
    fun dismissWithoutSaveDropsUnconfirmedDraftsAndDoesNotWriteLedger() = runBlocking {
        nextItems = listOf(txn(35.0, "午饭"))
        val vm = viewModel()
        vm.parseText("午饭35")

        vm.dismissConfirm()

        assertEquals(VoicePhase.IDLE, vm.state.value.phase)
        assertTrue(vm.state.value.drafts.isEmpty())
        assertEquals("", vm.state.value.rawText)
        assertTrue(app.container.repository.getAll().isEmpty())
    }

    @Test
    fun leavingPageWithoutSaveDropsDraftsAndNextRecognitionShowsOnlyCurrentItems() = runBlocking {
        val vm = viewModel()
        nextItems = listOf(txn(35.0, "午饭"), txn(12.0, "地铁"))
        vm.parseText("午饭35，地铁12")
        assertEquals(2, vm.state.value.drafts.size)

        vm.onHostStopped(changingConfigurations = false)
        assertEquals(VoicePhase.IDLE, vm.state.value.phase)
        assertTrue(vm.state.value.drafts.isEmpty())
        assertTrue(app.container.repository.getAll().isEmpty())

        nextItems = listOf(txn(18.0, "咖啡"))
        vm.parseText("咖啡18")

        assertEquals(VoicePhase.CONFIRM, vm.state.value.phase)
        assertEquals(listOf("咖啡"), vm.state.value.drafts.map { it.note })
        assertEquals(listOf(18.0), vm.state.value.drafts.map { it.amount })
        assertTrue(app.container.repository.getAll().isEmpty())
    }

    @Test
    fun secondRecognitionAfterCancelDoesNotKeepPreviousUnsavedDrafts() = runBlocking {
        val vm = viewModel()
        nextItems = listOf(txn(35.0, "午饭"))
        vm.parseText("午饭35")
        vm.dismissConfirm()

        nextItems = listOf(txn(28.5, "打车"))
        vm.parseText("打车28.5")

        assertEquals(VoicePhase.CONFIRM, vm.state.value.phase)
        assertEquals(1, vm.state.value.drafts.size)
        assertEquals("打车", vm.state.value.drafts.single().note)
        assertTrue(app.container.repository.getAll().isEmpty())
    }

    @Test
    fun explicitSavePersistsConfirmedDrafts() = runBlocking {
        nextItems = listOf(txn(35.0, "午饭"))
        val vm = viewModel()
        vm.parseText("午饭35")

        val saved = vm.saveDrafts()

        assertTrue(saved)
        assertEquals(VoicePhase.IDLE, vm.state.value.phase)
        assertTrue(vm.state.value.drafts.isEmpty())
        val rows = app.container.repository.getAll()
        assertEquals(1, rows.size)
        assertEquals(35.0, rows.single().amount, 0.001)
        assertEquals("午饭", rows.single().note)
        assertEquals("午饭35", rows.single().rawText)
    }

    @Test
    fun configurationChangeKeepsUnconfirmedDrafts() = runBlocking {
        nextItems = listOf(txn(35.0, "午饭"))
        val vm = viewModel()
        vm.parseText("午饭35")

        vm.onHostStopped(changingConfigurations = true)

        assertEquals(VoicePhase.CONFIRM, vm.state.value.phase)
        assertEquals("午饭", vm.state.value.drafts.single().note)
        assertTrue(app.container.repository.getAll().isEmpty())
    }

    private fun viewModel(): VoiceSessionViewModel {
        val factory = VoiceSessionViewModel.factoryForTests(
            container = app.container,
            parseUtterance = { text ->
                ParseOutcome(items = nextItems, rawText = text, engine = "test")
            },
        )
        return ViewModelProvider(store, factory)[VoiceSessionViewModel::class.java]
    }

    private fun txn(amount: Double, note: String) = ParsedTransaction(
        amount = amount,
        type = "expense",
        category = "餐饮",
        date = "2026-12-26",
        note = note,
        subcategory = "自己",
        detailCategory = "午餐",
    )
}
