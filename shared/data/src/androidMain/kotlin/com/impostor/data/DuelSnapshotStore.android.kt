package com.impostor.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEY_ALIAS = "com.impostor.duel.snapshot.v1"
private val HEADER = byteArrayOf(0x44, 0x55, 0x45, 0x4c, 1)
private val lock = Any()
private var duelContext: Context? = null

/** Call once with an application context before using the Android store. */
fun initializeDuelSnapshotStore(context: Context) {
    synchronized(lock) { duelContext = context.applicationContext }
}

actual fun platformDuelSnapshotStore(): DuelSnapshotStore = AndroidDuelSnapshotStore()

private class AndroidDuelSnapshotStore : DuelSnapshotStore {
    override fun read(): DuelSnapshotReadResult = synchronized(lock) {
        val context = duelContext ?: return@synchronized DuelSnapshotReadResult.TemporarilyUnavailable
        try {
            val file = File(context.noBackupFilesDir, "duel_snapshot")
            if (!fileExists(file)) return@synchronized DuelSnapshotReadResult.Empty
            val bytes = file.readBytes()
            if (bytes.size < HEADER.size + 12 + 16 || !bytes.copyOfRange(0, HEADER.size).contentEquals(HEADER)) {
                return@synchronized DuelSnapshotReadResult.Invalid
            }
            val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey
                ?: return@synchronized DuelSnapshotReadResult.Invalid
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, HEADER.size, 12))
            cipher.updateAAD(HEADER)
            val plain = cipher.doFinal(bytes, HEADER.size + 12, bytes.size - HEADER.size - 12)
            val text = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(plain)).toString()
            DuelSnapshotReadResult.Available(text)
        } catch (_: AEADBadTagException) {
            DuelSnapshotReadResult.Invalid
        } catch (_: KeyPermanentlyInvalidatedException) {
            DuelSnapshotReadResult.Invalid
        } catch (_: java.nio.charset.CharacterCodingException) {
            DuelSnapshotReadResult.Invalid
        } catch (_: Exception) {
            DuelSnapshotReadResult.TemporarilyUnavailable
        }
    }

    override fun write(snapshot: String): DuelSnapshotOperationResult = synchronized(lock) {
        val context = duelContext ?: return@synchronized DuelSnapshotOperationResult.Failure
        try {
            val plaintext = snapshot.encodeToByteArray(throwOnInvalidSequence = true)
            val directory = context.noBackupFilesDir
            val file = File(directory, "duel_snapshot")
            val temporary = File(directory, "duel_snapshot.tmp")
            val keys = keyStore()
            var key = keys.getKey(KEY_ALIAS, null) as? SecretKey
            if (key == null) {
                // Never replace a missing key while an existing snapshot might need recovery.
                if (fileExists(file)) return@synchronized DuelSnapshotOperationResult.Failure
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(
                    KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build(),
                )
                key = generator.generateKey()
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            check(cipher.iv.size == 12)
            cipher.updateAAD(HEADER)
            val encrypted = HEADER + cipher.iv + cipher.doFinal(plaintext)
            try {
                FileOutputStream(temporary).use { stream ->
                    stream.write(encrypted)
                    stream.fd.sync()
                }
                Os.rename(temporary.path, file.path)
                syncDirectory(directory)
            } finally {
                temporary.delete()
            }
            DuelSnapshotOperationResult.Success
        } catch (_: Exception) {
            DuelSnapshotOperationResult.Failure
        }
    }

    override fun delete(): DuelSnapshotOperationResult = synchronized(lock) {
        val context = duelContext ?: return@synchronized DuelSnapshotOperationResult.Failure
        try {
            val directory = context.noBackupFilesDir
            unlinkIfPresent(File(directory, "duel_snapshot"))
            unlinkIfPresent(File(directory, "duel_snapshot.tmp"))
            syncDirectory(directory)
            keyStore().deleteEntry(KEY_ALIAS)
            DuelSnapshotOperationResult.Success
        } catch (_: Exception) {
            DuelSnapshotOperationResult.Failure
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun fileExists(file: File): Boolean = try {
        Os.stat(file.path)
        true
    } catch (e: ErrnoException) {
        if (e.errno == OsConstants.ENOENT) false else throw e
    }

    private fun unlinkIfPresent(file: File) {
        try {
            Os.remove(file.path)
        } catch (e: ErrnoException) {
            if (e.errno != OsConstants.ENOENT) throw e
        }
    }

    private fun syncDirectory(directory: File) {
        val fd = Os.open(directory.path, OsConstants.O_RDONLY, 0)
        try {
            Os.fsync(fd)
        } finally {
            Os.close(fd)
        }
    }
}
