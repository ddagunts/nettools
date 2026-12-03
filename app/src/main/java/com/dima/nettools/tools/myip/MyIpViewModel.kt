package com.dima.nettools.tools.myip

import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.core.result.LineEvent

class MyIpViewModel : ToolViewModel(toolName = "MyIP") {
    fun runLookup() = run(target = "public IP", summary = "public IP lookup")
    override suspend fun execute(emit: (LineEvent) -> Unit) = MyIpEngine.run(emit)
    override fun favoriteLabel(): String = "My public IP"
}
