package com.dima.nettools.tools.netinfo

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.AppContainer
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent

class NetInfoViewModel(state: SavedStateHandle) : ToolViewModel(Tool.NetInfo, state) {
    override fun targetLabel() = "local"
    override fun summaryLabel() = "network info snapshot"
    override fun favoriteLabel() = "Network info"
    override suspend fun execute(emit: (LineEvent) -> Unit) = NetInfoEngine.run(AppContainer.appContext, emit)
}
