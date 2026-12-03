package com.dima.nettools.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

const val PACKAGE = "com.dima.nettools"
private const val TIMEOUT = 15_000L

/** The main path through the app: every tool once, plus the other tabs. Crashes fail the run. */
fun MacrobenchmarkScope.criticalUserJourney() {
    pressHome()
    startActivityAndWait()
    device.wait(Until.hasObject(By.text("Ping")), TIMEOUT)

    runTool("Ping", target = "127.0.0.1")
    runTool("DNS", target = "localhost")
    runTool("Port check", target = "127.0.0.1")
    runTool("Network info", target = null)
    runTool("Traceroute", target = "127.0.0.1")

    for (tab in listOf("History", "Favorites", "Settings", "Tools")) {
        device.findObject(By.text(tab))?.click()
        device.waitForIdle()
    }
}

private fun MacrobenchmarkScope.runTool(title: String, target: String?) {
    device.wait(Until.findObject(By.text(title)), TIMEOUT)?.click()
    device.wait(Until.hasObject(By.text("Run")), TIMEOUT)
    if (target != null) {
        device.findObject(By.clazz("android.widget.EditText"))?.text = target
        device.pressBack() // close the keyboard
    }
    device.findObject(By.text("Run"))?.click()
    // Running: the button reads "Stop" until the tool finishes.
    device.wait(Until.gone(By.text("Stop")), TIMEOUT * 2)
    device.findObject(By.desc("Back"))?.click()
    device.wait(Until.hasObject(By.text("Ping")), TIMEOUT)
}
