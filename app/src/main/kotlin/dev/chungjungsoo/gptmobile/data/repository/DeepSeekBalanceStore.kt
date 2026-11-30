package dev.chungjungsoo.gptmobile.data.repository

import dev.chungjungsoo.gptmobile.data.network.DeepSeekBalance
import dev.chungjungsoo.gptmobile.data.security.SecretVault
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class BalanceCacheEntry(val keyDigest: String, val balances: List<DeepSeekBalance>)

@Serializable
private data class BalanceCache(val entries: List<BalanceCacheEntry> = emptyList())

/** Keep balances and their key fingerprints in the same encrypted, no-backup vault as credentials. */
@Singleton
class DeepSeekBalanceStore @Inject constructor(private val vault: SecretVault) {
    private val mutex = Mutex()

    suspend fun read(profileUid: String, token: String): List<DeepSeekBalance>? = mutex.withLock {
        val keyDigest = digest(token)
        readCache(profileUid).entries.firstOrNull { it.keyDigest == keyDigest }?.balances
    }

    suspend fun save(profileUid: String, token: String, balances: List<DeepSeekBalance>) = mutex.withLock {
        val keyDigest = digest(token)
        val cache = readCache(profileUid)
        val next = BalanceCache(
            entries = (listOf(BalanceCacheEntry(keyDigest, balances)) + cache.entries.filterNot { it.keyDigest == keyDigest })
                .take(MAX_CACHED_KEYS)
        )
        val bytes = Json.encodeToString(BalanceCache.serializer(), next).encodeToByteArray()
        try {
            vault.put(reference(profileUid), bytes)
        } finally {
            bytes.fill(0)
        }
    }

    suspend fun delete(profileUid: String) = mutex.withLock { vault.delete(reference(profileUid)) }

    private suspend fun readCache(profileUid: String): BalanceCache {
        val bytes = vault.read(reference(profileUid)) ?: return BalanceCache()
        return try {
            runCatching { Json.decodeFromString(BalanceCache.serializer(), bytes.decodeToString()) }
                .getOrDefault(BalanceCache())
        } finally {
            bytes.fill(0)
        }
    }

    private fun reference(profileUid: String): String = "deepseek_balance_${digest(profileUid)}"

    private fun digest(value: String): String {
        val bytes = value.encodeToByteArray()
        return try {
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        } finally {
            bytes.fill(0)
        }
    }

    private companion object {
        const val MAX_CACHED_KEYS = 10
    }
}
