package ua.efir.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Перевіряє, чи потік зараз відповідає. Для HLS додатково перевіряє,
 * що у відповіді справжній плейлист (#EXTM3U), а не сторінка з помилкою.
 */
object StreamChecker {

    fun check(stream: Stream, timeoutMs: Int = 7_000): Boolean = try {
        Http.open(
            stream.url,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            connectTimeoutMs = timeoutMs,
            readTimeoutMs = timeoutMs,
        ).use { r ->
            if (r.code !in 200..299) return false
            val head = ByteArray(4096)
            var read = 0
            while (read < head.size) {
                val n = r.body.read(head, read, head.size - read)
                if (n <= 0) break
                read += n
            }
            if (read == 0) return false
            val text = String(head, 0, read, Charsets.UTF_8)
            val ct = r.contentType.orEmpty().lowercase()
            val looksHls = stream.url.contains(".m3u8", ignoreCase = true) || "mpegurl" in ct
            when {
                looksHls -> text.contains("#EXTM3U")
                "text/html" in ct -> false
                else -> true
            }
        }
    } catch (e: Exception) {
        false
    }

    /**
     * Перевіряє канали паралельно. Для кожного каналу перебирає потоки до першого робочого.
     * [onResult] викликається одразу після перевірки кожного каналу, щоб список оновлювався наживо.
     * Повертає індекс робочого потоку (або -1) для кожного id каналу.
     */
    suspend fun checkAll(
        channels: List<Channel>,
        parallelism: Int = 24,
        onResult: (channelId: String, workingStreamIndex: Int) -> Unit,
    ): Map<String, Int> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(parallelism)
        coroutineScope {
            channels.map { ch ->
                async {
                    semaphore.withPermit {
                        val idx = ch.streams.indexOfFirst { check(it) }
                        onResult(ch.id, idx)
                        ch.id to idx
                    }
                }
            }.awaitAll().toMap()
        }
    }
}
