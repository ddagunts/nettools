package com.dima.nettools.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dima.nettools.AppContainer
import com.dima.nettools.R
import com.dima.nettools.core.Tool
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.LineEvent.Done
import com.dima.nettools.core.result.LineEvent.Info
import com.dima.nettools.core.result.LineEvent.Output
import com.dima.nettools.core.result.LineEvent.Warn
import com.dima.nettools.core.result.Stat
import com.dima.nettools.core.result.Tone
import com.dima.nettools.history.FavoritesRepository
import com.dima.nettools.history.HistoryDb
import com.dima.nettools.history.HistoryRepository
import com.dima.nettools.settings.SettingsStore
import com.dima.nettools.tools.dns.DnsScreen
import com.dima.nettools.tools.dns.DnsViewModel
import com.dima.nettools.tools.http.HttpScreen
import com.dima.nettools.tools.http.HttpViewModel
import com.dima.nettools.tools.ping.PingScreen
import com.dima.nettools.tools.ping.PingStats
import com.dima.nettools.tools.ping.PingViewModel
import com.dima.nettools.tools.traceroute.TracerouteScreen
import com.dima.nettools.tools.traceroute.TracerouteViewModel
import com.dima.nettools.ui.screens.FavoritesScreen
import com.dima.nettools.ui.screens.HistoryScreen
import com.dima.nettools.ui.screens.SettingsScreen
import com.dima.nettools.ui.theme.NetToolsTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the main screens with realistic canned output, in light and dark, to
 * app/build/outputs/screenshots/. Doubles as a crash test for every screen's composition.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: HistoryDb

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HistoryDb::class.java).allowMainThreadQueries().build()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
            File.createTempFile("settings", ".preferences_pb").apply { delete() }
        }
        AppContainer.install(context, HistoryRepository(db.historyDao()), FavoritesRepository(db.favoritesDao()), SettingsStore(store))
        runBlocking {
            val h = AppContainer.historyRepository
            val out = listOf(Output("x"))
            h.record(Tool.Dns, "gmail.com", "MX gmail.com", mapOf("host" to "gmail.com"), out)
            h.record(Tool.Traceroute, "1.1.1.1", "traceroute 1.1.1.1 (Auto)", mapOf("host" to "1.1.1.1"), out)
            h.record(Tool.Ping, "8.8.8.8", "ping 8.8.8.8 (Auto)", mapOf("host" to "8.8.8.8"), out)
            h.record(Tool.Http, "https://example.com", "GET https://example.com", mapOf("url" to "https://example.com"), out)
            AppContainer.favoritesRepository.saveIfNew(Tool.Ping, "ping 8.8.8.8", mapOf("host" to "8.8.8.8"))
            AppContainer.favoritesRepository.saveIfNew(Tool.Dns, "MX gmail.com @1.1.1.1", mapOf("host" to "gmail.com"))
            AppContainer.favoritesRepository.saveIfNew(Tool.Port, "ports 22,80,443 on 192.168.1.1", mapOf("host" to "192.168.1.1"))
        }
    }

    @After
    fun tearDown() = db.close()

    // One composition per test (the rule allows a single setContent); screens are swapped through state.
    private var screen by mutableStateOf<(@Composable () -> Unit)?>(null)
    private var darkTheme by mutableStateOf(false)
    private var started = false

    private fun shoot(name: String, dark: Boolean = false, waitFor: String? = null, content: @Composable () -> Unit) {
        darkTheme = dark
        screen = content
        if (!started) {
            started = true
            compose.setContent { NetToolsTheme(darkTheme = darkTheme) { screen?.invoke() } }
        }
        compose.waitForIdle()
        // Room and DataStore load off the main thread; wait for the screen's data to arrive.
        if (waitFor != null) compose.waitUntil(5_000) { compose.onAllNodesWithText(waitFor, substring = true).fetchSemanticsNodes().isNotEmpty() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/outputs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val pingOutput: List<LineEvent> = buildList {
        add(Info("PING 1.1.1.1 (1.1.1.1) 56(64) bytes of data."))
        val rtts = listOf(14.21, 13.87, 15.02, 13.95)
        rtts.forEachIndexed { i, t -> add(Output("64 bytes from 1.1.1.1: icmp_seq=${i + 1} time=$t ms")) }
        add(Warn("icmp_seq=5 timeout"))
        val stats = PingStats(5, 4, rtts)
        add(stats.summary())
        add(Info(""))
        stats.lines("1.1.1.1").forEach { add(Info(it)) }
        add(Done("done"))
    }

    private fun pingVm() = PingViewModel(SavedStateHandle()).apply {
        host.value = "1.1.1.1"
        showOutput(pingOutput)
    }

    @Test fun home() {
        shoot("01-home-light", waitFor = "example.com") { NetToolsApp() }
        shoot("12-home-dark", dark = true, waitFor = "example.com") { NetToolsApp() }
    }

    @Test fun ping() {
        val vm = pingVm()
        shoot("02-ping-light") { PingScreen(onBack = {}, vm = vm) }
        shoot("13-ping-dark", dark = true) { PingScreen(onBack = {}, vm = vm) }
    }

    @Test fun traceroute() {
        val vm = TracerouteViewModel(SavedStateHandle()).apply {
            host.value = "1.1.1.1"
            showOutput(
                listOf(
                    Info("traceroute to 1.1.1.1 (1.1.1.1), 30 hops max"),
                    Output(" 1  router.lan (192.168.1.1)  ~1.8 ms  ~1.6 ms  ~1.7 ms"),
                    Output(" 2  100.64.0.1  ~8.9 ms  ~9.4 ms  ~8.7 ms"),
                    Output(" 3  ae1.cr1.fra.example.net (203.0.113.9)  ~12.1 ms  ~11.8 ms  ~12.4 ms"),
                    Output(" 4  *  *  *"),
                    Output(" 5  one.one.one.one (1.1.1.1)  13.92 ms  13.71 ms  14.05 ms"),
                    LineEvent.Summary(listOf(Stat("5", R.string.stat_hops), Stat("✓", R.string.stat_reached, Tone.Good), Stat("13.7 ms", R.string.stat_time))),
                    Info(""),
                    Info("~ = approximate (measured around the system ping); destination times are exact"),
                    Done("reached 1.1.1.1 in 5 hops"),
                )
            )
        }
        shoot("04-traceroute-light") { TracerouteScreen(onBack = {}, vm = vm) }
    }

    @Test fun dns() {
        // Through the Settings default, which the ViewModel applies when it starts.
        runBlocking { AppContainer.settings.setDefaultDnsResolver("9.9.9.9") }
        val vm = DnsViewModel(SavedStateHandle()).apply {
            host.value = "gmail.com"
            type.value = "MX"
            showOutput(
                listOf(
                    Info(";; ->>HEADER<<- opcode: QUERY, status: NOERROR, id: 4127"),
                    Info(";; flags: qr rd ra; QUERY: 1, ANSWER: 5, AUTHORITY: 0, ADDITIONAL: 1"),
                    Info(""),
                    Info(";; ANSWER SECTION:"),
                    Output("gmail.com.  3600  IN  MX  5 gmail-smtp-in.l.google.com."),
                    Output("gmail.com.  3600  IN  MX  10 alt1.gmail-smtp-in.l.google.com."),
                    Output("gmail.com.  3600  IN  MX  20 alt2.gmail-smtp-in.l.google.com."),
                    Output("gmail.com.  3600  IN  MX  30 alt3.gmail-smtp-in.l.google.com."),
                    Output("gmail.com.  3600  IN  MX  40 alt4.gmail-smtp-in.l.google.com."),
                    Info(""),
                    Info(";; SERVER: 9.9.9.9#53, UDP"),
                    Info(";; Query time: 23 ms"),
                    LineEvent.Summary(listOf(Stat("NOERROR", R.string.stat_status, Tone.Good), Stat("5", R.string.stat_answers), Stat("23 ms", R.string.stat_time))),
                    Done("NOERROR"),
                )
            )
        }
        shoot("05-dns-light") { DnsScreen(onBack = {}, vm = vm) }
    }

    @Test fun http() {
        val vm = HttpViewModel(SavedStateHandle()).apply {
            url.value = "https://example.com"
            showOutput(
                listOf(
                    Info("→ GET https://example.com/"),
                    Info("  User-Agent: NetTools/1.0.0 (Android)"),
                    Output("← 200 OK  (HTTP/2)"),
                    Info("  content-type: text/html"),
                    Info("  content-length: 1256"),
                    Info(""),
                    Info("TLS 1.3 · TLS_AES_128_GCM_SHA256"),
                    Info("  CN=*.example.com · expires 2027-01-15 (43 days)"),
                    Info(""),
                    Info("DNS 12 ms · connect 18 ms · TLS 31 ms · first byte 52 ms · total 54 ms"),
                    LineEvent.Summary(listOf(Stat("200", R.string.stat_status, Tone.Good), Stat("54 ms", R.string.stat_total), Stat("1.2 KB", R.string.stat_size))),
                    Done("HTTP 200"),
                )
            )
        }
        shoot("06-http-light") { HttpScreen(onBack = {}, vm = vm) }
    }

    @Test fun lists() {
        shoot("09-history-light", waitFor = "gmail.com") { HistoryScreen(onOpen = {}) }
        shoot("10-favorites-light", waitFor = "ping 8.8.8.8") { FavoritesScreen(onOpen = { _, _, _ -> }) }
        shoot("11-settings-light", waitFor = "Theme") { SettingsScreen() }
        shoot("14-history-dark", dark = true, waitFor = "gmail.com") { HistoryScreen(onOpen = {}) }
        shoot("15-settings-dark", dark = true, waitFor = "Theme") { SettingsScreen() }
    }
}
