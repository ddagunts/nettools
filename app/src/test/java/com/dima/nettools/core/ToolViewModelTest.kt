package com.dima.nettools.core

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dima.nettools.AppContainer
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.history.FavoritesRepository
import com.dima.nettools.history.HistoryDb
import com.dima.nettools.history.HistoryRepository
import com.dima.nettools.settings.AppSettings
import com.dima.nettools.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ToolViewModelTest {
    private lateinit var db: HistoryDb

    /** A tool that prints one line, then waits forever (until stopped). */
    private class FakeVm(state: SavedStateHandle) : ToolViewModel(Tool.Ping, state) {
        val host = state.getMutableStateFlow("host", "")
        val family = state.getMutableStateFlow("family", AddressFamily.Auto)
        var hang = true
        @Volatile var ranOnMainThread: Boolean? = null
        override fun canRun() = host.value.isNotBlank()
        override fun targetLabel() = host.value
        override fun applySettings(settings: AppSettings) { family.value = settings.defaultFamily }
        fun selectFamily(value: AddressFamily) {
            family.value = value
            rememberChoice { setDefaultFamily(value) }
        }
        override fun captureParams() = mapOf("host" to host.value)
        override fun restoreParams(params: Map<String, String>) { params["host"]?.let { host.value = it } }
        override suspend fun execute(emit: (LineEvent) -> Unit) {
            ranOnMainThread = Looper.myLooper() == Looper.getMainLooper()
            emit(LineEvent.Output("hello"))
            if (hang) awaitCancellation()
            emit(LineEvent.Done("done"))
        }
    }

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HistoryDb::class.java).allowMainThreadQueries().build()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
            File.createTempFile("settings", ".preferences_pb").apply { delete() }
        }
        AppContainer.install(context, HistoryRepository(db.historyDao()), FavoritesRepository(db.favoritesDao()), SettingsStore(store))
        runBlocking { AppContainer.settings.setDefaultFamily(AddressFamily.V6) }
    }

    @After fun tearDown() = db.close()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun awaitCondition(check: () -> Boolean) = runBlocking {
        withTimeout(5000) {
            while (!check()) {
                idle()
                kotlinx.coroutines.delay(10)
            }
        }
    }

    @Test fun `applies settings defaults on first creation`() {
        val vm = FakeVm(SavedStateHandle())
        awaitCondition { vm.family.value == AddressFamily.V6 }
    }

    @Test fun `a picked address family becomes the default for the next screen`() {
        val vm = FakeVm(SavedStateHandle())
        awaitCondition { vm.family.value == AddressFamily.V6 }
        vm.selectFamily(AddressFamily.V4)
        awaitCondition { runBlocking { AppContainer.settings.state.first().defaultFamily } == AddressFamily.V4 }
        val next = FakeVm(SavedStateHandle())
        awaitCondition { next.family.value == AddressFamily.V4 }
    }

    @Test fun `restoring a history entry does not change the defaults`() {
        runBlocking {
            AppContainer.historyRepository.record(Tool.Ping, "1.1.1.1", "s", mapOf("host" to "1.1.1.1", "family" to "V4"), listOf(LineEvent.Output("x")))
        }
        val id = runBlocking { AppContainer.historyRepository.observeList().first().single().id }
        val vm = FakeVm(SavedStateHandle(mapOf(Tool.ARG_HIST to id)))
        awaitCondition { vm.host.value == "1.1.1.1" }
        assertEquals(AddressFamily.V6, runBlocking { AppContainer.settings.state.first().defaultFamily })
    }

    @Test fun `stop ends the run, marks it stopped and records history once`() {
        val vm = FakeVm(SavedStateHandle())
        vm.host.value = "8.8.8.8"
        vm.start()
        awaitCondition { vm.lines.value.isNotEmpty() }
        assertTrue(vm.running.value)

        vm.start() // ignored while running
        vm.stop()
        awaitCondition { !vm.running.value }

        assertEquals(listOf("hello", "stopped"), vm.lines.value.map { it.text })
        val history = runBlocking { AppContainer.historyRepository.observeList().first() }
        assertEquals(1, history.size)
        assertEquals("8.8.8.8", history[0].target)
    }

    /** Android throws NetworkOnMainThreadException for any socket use on the main thread. */
    @Test fun `tools run off the main thread`() {
        val vm = FakeVm(SavedStateHandle()).apply { hang = false }
        vm.host.value = "8.8.8.8"
        vm.start()
        awaitCondition { !vm.running.value && vm.ranOnMainThread != null }
        assertEquals(false, vm.ranOnMainThread)
    }

    @Test fun `history run-again restores inputs and autoruns`() {
        runBlocking {
            AppContainer.historyRepository.record(Tool.Ping, "1.1.1.1", "s", mapOf("host" to "1.1.1.1"), listOf(LineEvent.Output("x")))
        }
        val id = runBlocking { AppContainer.historyRepository.observeList().first().single().id }
        val vm = FakeVm(SavedStateHandle(mapOf(Tool.ARG_HIST to id, Tool.ARG_AUTORUN to true))).apply { hang = false }
        awaitCondition { vm.lines.value.any { it is LineEvent.Done } }
        assertEquals("1.1.1.1", vm.host.value)
        awaitCondition { !vm.running.value }
    }

    @Test fun `favorites are de-duplicated`() = runBlocking {
        val repo = AppContainer.favoritesRepository
        assertTrue(repo.saveIfNew(Tool.Ping, "a", mapOf("host" to "x", "count" to "5")))
        assertFalse(repo.saveIfNew(Tool.Ping, "b", mapOf("count" to "5", "host" to "x")))
        assertTrue(repo.saveIfNew(Tool.Ping, "c", mapOf("host" to "y")))
    }

    @Test fun `params codec round-trips`() {
        val p = mapOf("a" to "1", "b" to "line\nbreak", "c" to "")
        assertEquals(p, ParamsCodec.decode(ParamsCodec.encode(p)))
        assertEquals(emptyMap<String, String>(), ParamsCodec.decode("not json"))
    }
}
