package com.dima.nettools.tools.netinfo

import com.dima.nettools.AppContainer
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent

class NetInfoViewModel : ToolViewModel(toolName = "NetInfo") {
    fun runDump() = run(target = "local", summary = "network info snapshot")
    override suspend fun execute(emit: (LineEvent) -> Unit) =
        NetInfoEngine.run(AppContainer.appContext, emit)
    override fun favoriteLabel(): String = "Network info"
}
