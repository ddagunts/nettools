package com.dima.nettools.tools.myip

import androidx.lifecycle.SavedStateHandle
import com.dima.nettools.core.Tool
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent

class MyIpViewModel(state: SavedStateHandle) : ToolViewModel(Tool.MyIp, state) {
    override fun targetLabel() = "public IP"
    override fun summaryLabel() = "public IP lookup"
    override fun favoriteLabel() = "My public IP"
    override suspend fun execute(emit: (LineEvent) -> Unit) = MyIpEngine.run(emit)
}
