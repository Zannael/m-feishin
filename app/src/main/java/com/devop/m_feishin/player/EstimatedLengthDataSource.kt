package com.devop.m_feishin.player

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException

/**
 * Wraps the HTTP data source for transcoded streams requested with `estimateContentLength=true`.
 *
 * The server's Content-Length is then only an estimate; when the real transcoded output is a
 * little shorter, the connection ends before the declared length and the HTTP stack throws
 * "unexpected end of stream". Near the end of the stream that is simply the end of the track, so
 * it's reported as end of input (the cache then records the real length) instead of a load error.
 * An early end further from the end is a genuine dropout and still propagates, so it's retried.
 */
@UnstableApi
class EstimatedLengthDataSource(private val upstream: DataSource) : DataSource by upstream {

    private var estimated = false
    private var openedLength = C.LENGTH_UNSET.toLong()
    private var bytesRead = 0L

    override fun open(dataSpec: DataSpec): Long {
        estimated = dataSpec.uri.getQueryParameter("estimateContentLength") == "true"
        bytesRead = 0L
        openedLength = upstream.open(dataSpec)
        return openedLength
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = try {
            upstream.read(buffer, offset, length)
        } catch (e: IOException) {
            if (estimated && isPrematureEnd(e) && isNearEnd()) return C.RESULT_END_OF_INPUT
            throw e
        }
        if (read > 0) bytesRead += read
        return read
    }

    private fun isNearEnd(): Boolean {
        if (openedLength == C.LENGTH_UNSET.toLong() || openedLength <= 0) return false
        val remaining = openedLength - bytesRead
        return remaining <= maxOf((openedLength * NEAR_END_FRACTION).toLong(), NEAR_END_MIN_BYTES)
    }

    private fun isPrematureEnd(error: Throwable): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is EOFException) return true
            if (cause is ProtocolException && cause.message?.contains("end of stream", ignoreCase = true) == true) return true
            if (cause.message?.contains("unexpected end of stream", ignoreCase = true) == true) return true
            cause = cause.cause
        }
        return false
    }

    class Factory(private val upstream: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource = EstimatedLengthDataSource(upstream.createDataSource())
    }

    private companion object {
        const val NEAR_END_FRACTION = 0.05
        const val NEAR_END_MIN_BYTES = 256L * 1024
    }
}
