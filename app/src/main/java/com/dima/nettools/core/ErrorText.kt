package com.dima.nettools.core

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Turns an exception into a one-line, human-readable error for the output pane. */
fun describeError(e: Throwable): String = when (e) {
    is UnknownHostException -> "could not resolve host" + (e.message?.let { ": $it" } ?: "")
    is SocketTimeoutException -> "timed out" + (e.message?.let { ": $it" } ?: "")
    is NoRouteToHostException -> "no route to host"
    is ConnectException -> "connection failed: ${e.message}"
    is SSLException -> "TLS error: ${e.message}"
    is IllegalArgumentException -> "invalid input: ${e.message}"
    else -> "error: ${e.message ?: e.javaClass.simpleName}"
}
