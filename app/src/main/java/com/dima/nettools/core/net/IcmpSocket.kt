package com.dima.nettools.core.net

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.Closeable
import java.io.FileDescriptor
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * Unprivileged ICMP echo socket (SOCK_DGRAM + IPPROTO_ICMP[V6]).
 *
 * Waits with poll(2) in short slices instead of SO_RCVTIMEO: poll works on every supported API
 * level (setsockoptTimeval needs API 29) and lets a cancelled coroutine stop within ~100 ms.
 * The kernel fills in the identifier and checksum, and only delivers replies for this socket.
 */
class IcmpSocket private constructor(
    private val fd: FileDescriptor,
    val isV6: Boolean,
) : Closeable {

    val echoRequestType: Int = if (isV6) 128 else 8
    val echoReplyType: Int = if (isV6) 129 else 0

    fun send(packet: ByteArray, target: InetAddress) {
        Os.sendto(fd, packet, 0, packet.size, 0, target, 0)
    }

    /**
     * Waits up to [timeoutMs] for one datagram. Returns null on timeout.
     * Throws CancellationException promptly if the calling coroutine is cancelled.
     */
    suspend fun receive(buffer: ByteArray, timeoutMs: Long): Received? {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        while (true) {
            currentCoroutineContext().ensureActive()
            val remainingMs = (deadline - System.nanoTime()) / 1_000_000L
            if (remainingMs <= 0) return null
            val pollFd = StructPollfd().apply {
                fd = this@IcmpSocket.fd
                events = OsConstants.POLLIN.toShort()
            }
            val ready = try {
                Os.poll(arrayOf(pollFd), minOf(remainingMs, SLICE_MS).toInt())
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EINTR) 0 else throw e
            }
            if (ready <= 0) continue
            val from = InetSocketAddress(0)
            val n = try {
                Os.recvfrom(fd, buffer, 0, buffer.size, MSG_DONTWAIT, from)
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EAGAIN) continue else throw e
            }
            return Received(n, from.address, System.nanoTime())
        }
    }

    override fun close() {
        try {
            Os.close(fd)
        } catch (_: ErrnoException) {
            // already closed
        }
    }

    data class Received(val length: Int, val from: InetAddress?, val atNanos: Long)

    companion object {
        private const val SLICE_MS = 100L

        /** Linux MSG_DONTWAIT (same value on every Android ABI); not exposed by OsConstants. */
        private const val MSG_DONTWAIT = 0x40

        /** Opens a socket for [target]'s family, or returns null if the kernel forbids it. */
        fun openFor(target: InetAddress): IcmpSocket? {
            val v6 = target is Inet6Address
            return try {
                val fd = Os.socket(
                    if (v6) OsConstants.AF_INET6 else OsConstants.AF_INET,
                    OsConstants.SOCK_DGRAM,
                    if (v6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP,
                )
                IcmpSocket(fd, v6)
            } catch (_: ErrnoException) {
                null
            }
        }

        /** ICMP echo header + payload. Checksum and identifier are rewritten by the kernel. */
        fun buildEcho(type: Int, sequence: Int, payload: ByteArray): ByteArray {
            val buf = ByteArray(8 + payload.size)
            buf[0] = type.toByte()
            buf[6] = (sequence ushr 8).toByte()
            buf[7] = (sequence and 0xFF).toByte()
            payload.copyInto(buf, 8)
            return buf
        }

        fun sequenceOf(packet: ByteArray): Int =
            ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)
    }
}
