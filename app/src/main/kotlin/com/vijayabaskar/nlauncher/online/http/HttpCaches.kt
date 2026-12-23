package com.vijayabaskar.nlauncher.online.http

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

/** A body as cached: what was fetched and when. */
class CachedResponse(
    val body: ByteArray,
    val contentType: String?,
    val finalUrl: String,
    val fetchedAt: Instant,
    /** True when the server sent more than was read. */
    val truncated: Boolean = false,
) {
    fun isFresh(now: Instant, ttl: Duration): Boolean {
        val age = Duration.between(fetchedAt, now)
        return !age.isNegative && age < ttl
    }
}

/**
 * Bodies kept in memory, least recently used dropped first once their total passes [maxBytes].
 * Entries are never expired here: each read decides with its own TTL through [CachedResponse.isFresh].
 */
class MemoryCache(private val maxBytes: Int) {
    private val entries = LinkedHashMap<String, CachedResponse>(INITIAL_CAPACITY, LOAD_FACTOR, true)
    private var totalBytes = 0

    @Synchronized
    fun get(key: String): CachedResponse? = entries[key]

    @Synchronized
    fun put(key: String, response: CachedResponse) {
        if (response.body.size > maxBytes) return
        entries.remove(key)?.let { old -> totalBytes -= old.body.size }
        entries[key] = response
        totalBytes += response.body.size
        val iterator = entries.entries.iterator()
        while (totalBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next()
            totalBytes -= eldest.value.body.size
            iterator.remove()
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        totalBytes = 0
    }

    private companion object {
        const val INITIAL_CAPACITY = 16
        const val LOAD_FACTOR = 0.75f
    }
}

/**
 * Bodies kept as files in [directory], one per key, named by the key's SHA-256 so no address or
 * query shows in a file name. Past [maxBytes] in total, the least recently written go first.
 *
 * A TTL never deletes a file: a stale entry is still the last good answer, which a caller may want
 * when the network fails. Unreadable files read as missing.
 */
class DiskCache(private val directory: File, private val maxBytes: Long) {
    @Synchronized
    fun get(key: String): CachedResponse? {
        val file = fileFor(key)
        if (!file.isFile) return null
        return try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                if (input.readInt() != FORMAT_VERSION) return null
                val fetchedAt = Instant.ofEpochMilli(input.readLong())
                val contentType = input.readUTF().ifEmpty { null }
                val finalUrl = input.readUTF()
                val truncated = input.readBoolean()
                val size = input.readInt()
                // A damaged file can claim any size, and a huge one would run out of memory.
                if (size < 0 || size > file.length()) return null
                val body = ByteArray(size)
                input.readFully(body)
                CachedResponse(body, contentType, finalUrl, fetchedAt, truncated)
            }
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun put(key: String, response: CachedResponse) {
        if (response.body.size > maxBytes) return
        try {
            directory.mkdirs()
            val target = fileFor(key)
            val partial = File(directory, target.name + PARTIAL_SUFFIX)
            DataOutputStream(partial.outputStream().buffered()).use { output ->
                output.writeInt(FORMAT_VERSION)
                output.writeLong(response.fetchedAt.toEpochMilli())
                output.writeUTF(response.contentType.orEmpty())
                output.writeUTF(response.finalUrl)
                output.writeBoolean(response.truncated)
                output.writeInt(response.body.size)
                output.write(response.body)
            }
            // A rename replaces the old entry whole, so a reader never sees half a file.
            if (!partial.renameTo(target)) partial.delete()
            trim(keep = target)
        } catch (_: Exception) {
            // A full or read-only disk only costs the cache.
        }
    }

    private fun trim(keep: File) {
        val files = directory.listFiles { file -> file.isFile && !file.name.endsWith(PARTIAL_SUFFIX) }.orEmpty()
        var total = files.sumOf(File::length)
        for (file in files.sortedBy(File::lastModified)) {
            if (total <= maxBytes) return
            if (file == keep) continue
            total -= file.length()
            file.delete()
        }
    }

    private fun fileFor(key: String): File = File(directory, sha256Hex(key))

    private companion object {
        const val FORMAT_VERSION = 1
        const val PARTIAL_SUFFIX = ".partial"
    }
}

private fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { byte -> "%02x".format(byte) }
