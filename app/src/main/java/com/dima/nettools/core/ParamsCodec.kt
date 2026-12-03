package com.dima.nettools.core

import org.json.JSONObject

/** Serializes a tool's input snapshot (favorites, history "run again"). */
object ParamsCodec {
    fun encode(params: Map<String, String>): String =
        JSONObject().apply { params.forEach { (k, v) -> put(k, v) } }.toString()

    fun decode(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            obj.keys().asSequence().associateWith { obj.optString(it, "") }
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
